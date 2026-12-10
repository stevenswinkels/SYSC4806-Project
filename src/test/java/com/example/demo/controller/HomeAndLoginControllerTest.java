package com.example.demo.controller;

import com.example.demo.config.SecurityConfig;
import com.example.demo.model.Professor;
import com.example.demo.repository.ApplicantRepository;
import com.example.demo.services.ProfessorAccess;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.util.HashSet;
import java.util.Optional;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

// the home page, the login page and the 403 page. the header changes with the role, so each role is checked
@WebMvcTest({HomeController.class, LoginController.class, AccessDeniedController.class})
@Import(SecurityConfig.class)
class HomeAndLoginControllerTest {

    @Autowired
    MockMvc mvc;

    @MockBean
    ProfessorAccess professorAccess;

    @MockBean
    ApplicantRepository applicantRepository;

    @BeforeEach
    void setUpProfessorProfile() {
        Professor professor = new Professor("Dr. Turing", "turing@example.com", new HashSet<>());
        ReflectionTestUtils.setField(professor, "id", 1L);
        when(professorAccess.currentProfessor(any())).thenReturn(Optional.of(professor));
        when(applicantRepository.countByAssignedProfessor(professor)).thenReturn(1L);
    }

    // ---------- home page ----------

    @Test
    void visitorSeesTheHomePageWithTheStaffSignInLink() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("index"))
                .andExpect(model().attribute("signedIn", false))
                .andExpect(content().string(containsString("Graduate Admissions Management System")))
                .andExpect(content().string(containsString("Staff sign-in")))
                .andExpect(content().string(not(containsString("Sign out"))));
    }

    @Test
    void visitorDoesNotSeeAdminShortcuts() throws Exception {
        mvc.perform(get("/"))
                .andExpect(content().string(not(containsString("Create a professor profile"))))
                .andExpect(content().string(not(containsString("Deadlines"))))
                .andExpect(content().string(not(containsString("Decisions"))));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminSeesTheAdminLinksAndCanCreateProfessors() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("isAdmin", true))
                .andExpect(model().attribute("isProfessor", false))
                .andExpect(content().string(containsString("Create a professor profile")))
                .andExpect(content().string(containsString("Decisions")))
                .andExpect(content().string(containsString("Deadlines")))
                .andExpect(content().string(containsString("Sign out")))
                .andExpect(content().string(not(containsString("Staff sign-in"))));
    }

    @Test
    @WithMockUser(roles = "PROFESSOR")
    void professorSeesTheirApplicantsMenuLinkButNoAdminLinks() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("isProfessor", true))
                .andExpect(model().attribute("isAdmin", false))
                .andExpect(content().string(containsString("View applicants")))
                .andExpect(content().string(containsString("Sign out")))
                .andExpect(content().string(not(containsString("Create a professor profile"))))
                .andExpect(content().string(not(containsString("Decisions"))));
    }

    @Test
    void homePageAlwaysLinksToTheApplicationForm() throws Exception {
        mvc.perform(get("/"))
                .andExpect(content().string(containsString("Apply to the program")));
    }

    // ---------- login page ----------

    @Test
    void loginPageShowsTheForm() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("login"))
                .andExpect(content().string(containsString("Sign in")))
                .andExpect(content().string(containsString("name=\"username\"")))
                .andExpect(content().string(containsString("name=\"password\"")))
                .andExpect(content().string(not(containsString("Invalid email or password."))));
    }

    @Test
    void loginFormPostsToLogin() throws Exception {
        mvc.perform(get("/login"))
                .andExpect(content().string(containsString("action=\"/login\"")))
                .andExpect(content().string(containsString("method=\"post\"")));
    }

    @Test
    void loginPageShowsAnErrorAfterAFailedAttempt() throws Exception {
        mvc.perform(get("/login").param("error", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Invalid email or password.")));
    }

    @Test
    void loginPageConfirmsALogout() throws Exception {
        mvc.perform(get("/login").param("logout", ""))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("You have been signed out.")));
    }

    // ---------- access denied page ----------

    @Test
    void accessDeniedPageIsPublicAndReturns403() throws Exception {
        mvc.perform(get("/access-denied"))
                .andExpect(status().isForbidden())
                .andExpect(view().name("error/403"))
                .andExpect(content().string(containsString("Access restricted")))
                .andExpect(content().string(containsString("Return home")));
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void accessDeniedPageSendsAnAdminBackToTheDashboard() throws Exception {
        mvc.perform(get("/access-denied"))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("Administrator dashboard")))
                .andExpect(content().string(not(containsString("Return home"))));
    }

    @Test
    @WithMockUser(roles = "PROFESSOR")
    void accessDeniedPageSendsAProfessorBackToTheirApplicants() throws Exception {
        mvc.perform(get("/access-denied"))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("My applicants")))
                .andExpect(content().string(not(containsString("Administrator dashboard"))));
    }
}