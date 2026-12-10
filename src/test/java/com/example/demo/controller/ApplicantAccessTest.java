package com.example.demo.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ApplicantAccessTest {

    @Autowired MockMvc mvc;

    @Test
    void signupPageIsPublic() throws Exception {
        mvc.perform(get("/signup")).andExpect(status().isOk());
    }

    @Test
    void applyPageIsPublic() throws Exception {
        mvc.perform(get("/apply")).andExpect(status().isOk());
    }

    @Test
    void dashboardRedirectsAnonymousUsersToLogin() throws Exception {
        mvc.perform(get("/applicant/dashboard"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    @WithMockUser(username = "prof@example.com", roles = "PROFESSOR")
    void dashboardIsNotAvailableToProfessors() throws Exception {
        mvc.perform(get("/applicant/dashboard"))
                .andExpect(result -> {
                    int s = result.getResponse().getStatus();
                    if (s != 403 && s != 302) throw new AssertionError("Expected 403 or redirect, got " + s);
                });
    }

    @Test
    @WithMockUser(username = "new@example.com", roles = "APPLICANT")
    void dashboardShowsApplyPromptWhenNoApplicationExists() throws Exception {
        mvc.perform(get("/applicant/dashboard"))
                .andExpect(status().isOk())
                .andExpect(view().name("applicant-dashboard"))
                .andExpect(model().attributeDoesNotExist("applicant"));
    }

    @Test
    @WithMockUser(username = "new@example.com", roles = "APPLICANT")
    void applyPageLocksEmailForApplicants() throws Exception {
        mvc.perform(get("/apply"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("emailLocked", true));
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "ADMIN")
    void applyPageDoesNotLockEmailForAdmins() throws Exception {
        mvc.perform(get("/apply"))
                .andExpect(status().isOk())
                .andExpect(model().attribute("emailLocked", false));
    }
}