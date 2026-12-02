package com.example.demo.controller;

import com.example.demo.model.Applicant;
import com.example.demo.model.Professor;
import com.example.demo.repository.ApplicantRepository;
import com.example.demo.repository.ProfessorRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
class UiEndpointReachabilityTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ProfessorRepository professors;

    @Autowired
    private ApplicantRepository applicants;

    private Long professorId(String email) {
        return professors.findAll().stream()
                .filter(professor -> professor.getEmail().equals(email))
                .map(Professor::getId)
                .findFirst()
                .orElseThrow();
    }

    private Long noethersApplicantId(Long professorId) {
        return applicants.findAll().stream()
                .filter(applicant -> applicant.getAssignedProfessor() != null
                        && applicant.getAssignedProfessor().getId().equals(professorId))
                .map(Applicant::getId)
                .findFirst()
                .orElseThrow();
    }

    @Test
    void publicPagesRenderAndProtectedPagesRequireAuthentication() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(view().name("index"));
        mvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(view().name("login"));
        mvc.perform(get("/apply"))
                .andExpect(status().isOk())
                .andExpect(view().name("apply"));
        mvc.perform(get("/admin"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    @WithUserDetails("admin@example.com")
    void adminPagesRender() throws Exception {
        Long professorId = professorId("noether@example.com");
        mvc.perform(get("/admin"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/dashboard"));
        mvc.perform(get("/admin/applications"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/applications"));
        mvc.perform(get("/admin/applications/" + noethersApplicantId(professorId)))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/application"));
        mvc.perform(get("/professor/create"))
                .andExpect(status().isOk())
                .andExpect(view().name("professor/create-profile"));
        mvc.perform(get("/professor/" + professorId + "/profile/edit"))
                .andExpect(status().isOk())
                .andExpect(view().name("professor/edit-profile"));
    }

    @Test
    @WithUserDetails("noether@example.com")
    void professorPagesRenderAndHomeRoutesToTheirReviewList() throws Exception {
        Long professorId = professorId("noether@example.com");
        Long applicantId = noethersApplicantId(professorId);

        mvc.perform(get("/professor/applicants"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/evaluations/" + professorId));
        mvc.perform(get("/evaluations/" + professorId))
                .andExpect(status().isOk())
                .andExpect(view().name("applicant-review/profs-applicants"));
        mvc.perform(get("/evaluations/" + professorId + "/" + applicantId))
                .andExpect(status().isOk())
                .andExpect(view().name("applicant-review/review-applicant"));
        mvc.perform(get("/professor/" + professorId + "/profile/edit"))
                .andExpect(status().isOk())
                .andExpect(view().name("professor/edit-profile"));
    }

    @Test
    @WithUserDetails("noether@example.com")
    void professorCannotReachAdminPages() throws Exception {
        mvc.perform(get("/admin"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/admin/applications"))
                .andExpect(status().isForbidden());
    }
}
