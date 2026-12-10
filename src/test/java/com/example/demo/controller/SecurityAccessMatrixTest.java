package com.example.demo.controller;

import com.example.demo.model.Professor;
import com.example.demo.repository.ProfessorRepository;
import com.example.demo.services.AccountUserDetailsService;
import com.example.demo.services.MailSenderService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * One place that checks who can open which page. Every row is: who is signed in, the URL, the expected status.
 * 200 = page opens, 302 = sent somewhere else (the login page when nobody is signed in), 403 = not allowed.
 * The passwords are set here so the real sign-in can be tested too.
 */
@SpringBootTest(properties = {"app.admin.password=AdminPass123", "app.professor.password=ProfPass123"})
@AutoConfigureMockMvc
class SecurityAccessMatrixTest {

    @Autowired MockMvc mvc;
    @Autowired ProfessorRepository professors;
    @Autowired AccountUserDetailsService users;
    @MockBean MailSenderService mailSenderService;

    private Long idOf(String email) {
        return professors.findAll().stream()
                .filter(p -> p.getEmail().equals(email))
                .map(Professor::getId)
                .findFirst().orElseThrow();
    }

    // {turing} and {noether} in a url become the real professor ids
    private String fill(String url) {
        return url.replace("{turing}", idOf("turing@example.com").toString())
                .replace("{noether}", idOf("noether@example.com").toString());
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, String who) {
        if (who.equals("anonymous")) {
            return request;
        }
        return request.with(user(users.loadUserByUsername(who)));
    }

    // ---------- the matrix of pages ----------

    @ParameterizedTest(name = "{0} opens {1} -> {2}")
    @CsvSource({
            // nobody signed in: public pages open, everything else goes to the login page
            "anonymous, /, 200",
            "anonymous, /login, 200",
            "anonymous, /apply, 200",
            "anonymous, /access-denied, 403",
            "anonymous, /admin, 302",
            "anonymous, /admin/applications, 302",
            "anonymous, /admin/deadlines, 302",
            "anonymous, /professor/create, 302",
            "anonymous, /professor/applicants, 302",
            "anonymous, /professor/{turing}/profile/edit, 302",
            "anonymous, /evaluations/{turing}, 302",

            // the admin
            "admin@example.com, /, 200",
            "admin@example.com, /apply, 200",
            "admin@example.com, /admin, 200",
            "admin@example.com, /admin/applications, 200",
            "admin@example.com, /admin/deadlines, 200",
            "admin@example.com, /professor/create, 200",
            "admin@example.com, /professor/{turing}/profile/edit, 200",
            "admin@example.com, /professor/applicants, 403",
            "admin@example.com, /evaluations/{turing}, 403",

            // a professor, on their own pages and on someone else's
            "turing@example.com, /, 200",
            "turing@example.com, /apply, 200",
            "turing@example.com, /admin, 403",
            "turing@example.com, /admin/applications, 403",
            "turing@example.com, /admin/deadlines, 403",
            "turing@example.com, /professor/create, 403",
            "turing@example.com, /professor/applicants, 302",
            "turing@example.com, /professor/{turing}/profile/edit, 200",
            "turing@example.com, /professor/{noether}/profile/edit, 403",
            "turing@example.com, /evaluations/{turing}, 200",
            "turing@example.com, /evaluations/{noether}, 403"
    })
    void pageAccessDependsOnWhoIsSignedIn(String who, String url, int expected) throws Exception {
        mvc.perform(as(get(fill(url)), who))
                .andExpect(status().is(expected));
    }

    @Test
    void visitorsAreSentToTheLoginPage() throws Exception {
        mvc.perform(get("/admin"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void staticFilesAreOpenToEveryone() throws Exception {
        mvc.perform(get("/css/style.css"))
                .andExpect(status().isOk());
    }

    // ---------- actions that change data ----------

    @Test
    void professorCannotRecordAFinalDecision() throws Exception {
        mvc.perform(as(post("/admin/applications/1/decision").param("decision", "ADMIT").with(csrf()),
                        "turing@example.com"))
                .andExpect(status().isForbidden());
    }

    @Test
    void professorCannotRouteApplications() throws Exception {
        mvc.perform(as(post("/admin/applications/route").param("professorId", "1").with(csrf()),
                        "turing@example.com"))
                .andExpect(status().isForbidden());
    }

    @Test
    void professorCannotChangeTheDeadlines() throws Exception {
        mvc.perform(as(post("/admin/deadlines/application").param("deadline", "2030-01-01T10:00").with(csrf()),
                        "turing@example.com"))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminCannotSubmitAProfessorsEvaluation() throws Exception {
        mvc.perform(as(post("/evaluations/" + idOf("turing@example.com") + "/1")
                                .param("decision", "DONT_RECOMMEND").with(csrf()),
                        "admin@example.com"))
                .andExpect(status().isForbidden());
    }

    @Test
    void professorCannotSubmitAnEvaluationForAnotherProfessor() throws Exception {
        mvc.perform(as(post("/evaluations/" + idOf("noether@example.com") + "/1")
                                .param("decision", "DONT_RECOMMEND").with(csrf()),
                        "turing@example.com"))
                .andExpect(status().isForbidden());
    }

    @Test
    void visitorPostingToAnAdminUrlIsSentToLogin() throws Exception {
        mvc.perform(post("/admin/applications/1/decision").param("decision", "ADMIT").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    void aPostWithoutACsrfTokenIsRejected() throws Exception {
        mvc.perform(as(post("/admin/deadlines/application").param("deadline", "2030-01-01T10:00"),
                        "admin@example.com"))
                .andExpect(status().isForbidden());
    }

    @Test
    void theApplicationFormAlsoNeedsACsrfToken() throws Exception {
        mvc.perform(post("/apply")
                        .param("fullName", "No Token")
                        .param("email", "notoken@example.com")
                        .param("desiredResearchField", "Robotics"))
                .andExpect(status().isForbidden());
    }

    // ---------- signing in and out ----------

    @Test
    void adminSignsInAndLandsOnTheDashboard() throws Exception {
        mvc.perform(post("/login")
                        .param("username", "admin@example.com")
                        .param("password", "AdminPass123")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin"));
    }

    @Test
    void professorSignsInAndLandsOnTheirApplicants() throws Exception {
        mvc.perform(post("/login")
                        .param("username", "turing@example.com")
                        .param("password", "ProfPass123")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/professor/applicants"));
    }

    @Test
    void emailAtSignInIsNotCaseSensitive() throws Exception {
        mvc.perform(post("/login")
                        .param("username", "ADMIN@Example.com")
                        .param("password", "AdminPass123")
                        .with(csrf()))
                .andExpect(redirectedUrl("/admin"));
    }

    @Test
    void wrongPasswordIsRejected() throws Exception {
        mvc.perform(post("/login")
                        .param("username", "admin@example.com")
                        .param("password", "not-the-password")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void unknownAccountIsRejected() throws Exception {
        mvc.perform(post("/login")
                        .param("username", "nobody@example.com")
                        .param("password", "AdminPass123")
                        .with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?error"));
    }

    @Test
    void signingOutGoesBackToTheLoginPage() throws Exception {
        mvc.perform(as(post("/logout").with(csrf()), "admin@example.com"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?logout"));
    }
}