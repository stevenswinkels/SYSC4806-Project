package com.example.demo.controller;

import com.example.demo.model.Applicant;
import com.example.demo.model.ApplicationStatus;
import com.example.demo.model.FinalDecision;
import com.example.demo.model.Evaluation;
import com.example.demo.model.Professor;
import com.example.demo.repository.ApplicantRepository;
import com.example.demo.services.AdminDecisionService;
import com.example.demo.services.ProfessorAccess;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;
import java.util.HashSet;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;

@WebMvcTest(AdminDecisionController.class)
@AutoConfigureMockMvc(addFilters = false)
class AdminDecisionControllerTest {

    @Autowired
    MockMvc mvc;

    @MockBean
    AdminDecisionService service;

    @MockBean
    ApplicantRepository applicantRepository;

    @MockBean
    ProfessorAccess professorAccess;

    Applicant applicant;

    @BeforeEach
    void setup() throws Exception {
        applicant = new Applicant();
        applicant.setId(1L);
        applicant.setFullName("John Doe");
        applicant.setEmail("student@example.org");
        applicant.setDesiredResearchField("research field");
        applicant.setSubmittedAt(LocalDateTime.now());
        applicant.setStatus(ApplicationStatus.RECOMMEND_WITH_FUNDING);

        when(service.getApplicantsWithRecommendations()).thenReturn(List.of(applicant));
        when(service.getApplicant(1L)).thenReturn(applicant);
    }

    @Test
    void listPageShowsRecommendedApplicants() throws Exception {
        mvc.perform(get("/admin/applications"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/applications"))
                .andExpect(content().string(containsString("John Doe")));
    }

    @Test
    void detailPageShowsApplicant() throws Exception {
        mvc.perform(get("/admin/applications/1"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/application"))
                .andExpect(model().attributeExists("applicant"))
                .andExpect(content().string(containsString("John Doe")));
    }

    @Test
    void detailPageShowsProfessorEvaluations() throws Exception {
        Professor prof = new Professor("Dr. Euler", "euler@example.com", new HashSet<>());
        Evaluation evaluation = new Evaluation(applicant, prof, ApplicationStatus.RECOMMEND_NO_FUNDING, LocalDateTime.now());
        when(service.getEvaluations(1L)).thenReturn(List.of(evaluation));

        mvc.perform(get("/admin/applications/1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Dr. Euler")))
                .andExpect(content().string(containsString("RECOMMEND_NO_FUNDING")));
    }

    @Test
    void submittingDecisionRedirectsToDetailPage() throws Exception {
        mvc.perform(post("/admin/applications/1/decision").param("decision", "ADMIT"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/applications/1"));

        verify(service).recordFinalDecision(1L, FinalDecision.ADMIT);
    }

    @Test
    void decidedApplicationShowsRecommendationAndFinalDecision() throws Exception {
        applicant.setStatus(ApplicationStatus.DECIDED);
        applicant.setFinalDecision(FinalDecision.ADMIT);
        Professor prof = new Professor("Dr. Euler", "euler@example.com", new HashSet<>());
        Evaluation evaluation = new Evaluation(applicant, prof,
                ApplicationStatus.RECOMMEND_WITH_FUNDING, LocalDateTime.now());
        when(service.getEvaluations(1L)).thenReturn(List.of(evaluation));

        mvc.perform(get("/admin/applications/1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<td id=\"recommendation\">RECOMMEND_WITH_FUNDING</td>")))
                .andExpect(content().string(containsString("<td id=\"finalDecision\">ADMIT</td>")));
    }
}