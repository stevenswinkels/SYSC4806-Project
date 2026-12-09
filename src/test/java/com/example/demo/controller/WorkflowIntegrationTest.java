package com.example.demo.controller;

import com.example.demo.model.Applicant;
import com.example.demo.model.ApplicationStatus;
import com.example.demo.model.Evaluation;
import com.example.demo.model.FinalDecision;
import com.example.demo.model.Professor;
import com.example.demo.repository.ApplicantRepository;
import com.example.demo.repository.EvaluationRepository;
import com.example.demo.repository.ProfessorRepository;
import com.example.demo.services.AccountUserDetailsService;
import com.example.demo.services.DeadlineService;
import com.example.demo.services.MailSenderService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * Runs the whole admissions workflow through the real controllers, services and database:
 * an applicant applies, the admin routes the application, the professor gives a verdict,
 * the admin makes the final decision. Only the email sender is a mock.
 * Every test is rolled back at the end, so the data does not leak into other tests.
 *
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class WorkflowIntegrationTest {

    private static final byte[] PDF_BYTES = "%PDF-1.4 workflow test".getBytes();

    @Autowired MockMvc mvc;
    @Autowired ApplicantRepository applicants;
    @Autowired ProfessorRepository professors;
    @Autowired EvaluationRepository evaluations;
    @Autowired AccountUserDetailsService users;
    @Autowired DeadlineService deadlineService;
    @MockBean MailSenderService mailSenderService;

    // ---------- helpers ----------

    private Long idOf(String professorEmail) {
        return professors.findAll().stream()
                .filter(p -> p.getEmail().equals(professorEmail))
                .map(Professor::getId)
                .findFirst().orElseThrow();
    }

    private MockHttpServletRequestBuilder as(MockHttpServletRequestBuilder request, String email) {
        return request.with(user(users.loadUserByUsername(email)));
    }

    private MockMultipartFile pdf(String name) {
        return new MockMultipartFile("files", name, "application/pdf", PDF_BYTES);
    }

    /** Submits the application form as a visitor and returns the id of the new applicant. */
    private Long apply(String email, MockMultipartFile... files) throws Exception {
        MockMultipartHttpServletRequestBuilder request = multipart("/apply");
        request.param("fullName", "Workflow Tester");
        request.param("email", email);
        request.param("desiredResearchField", "Robotics");
        request.param("professorIds", idOf("turing@example.com").toString());
        for (MockMultipartFile file : files) {
            request.file(file);
        }
        String redirect = mvc.perform(request.with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andReturn().getResponse().getRedirectedUrl();
        assertNotNull(redirect);
        assertTrue(redirect.startsWith("/apply/confirmation/"), "unexpected redirect " + redirect);
        return Long.valueOf(redirect.substring(redirect.lastIndexOf('/') + 1));
    }

    private void routeToTuring(Long applicantId) throws Exception {
        mvc.perform(as(post("/admin/applications/" + applicantId + "/route")
                        .param("professorId", idOf("turing@example.com").toString())
                        .with(csrf()), "admin@example.com"))
                .andExpect(redirectedUrl("/admin"));
    }

    private void turingGivesVerdict(Long applicantId, String verdict) throws Exception {
        Long turing = idOf("turing@example.com");
        mvc.perform(as(post("/evaluations/" + turing + "/" + applicantId)
                        .param("decision", verdict)
                        .with(csrf()), "turing@example.com"))
                .andExpect(redirectedUrl("/evaluations/" + turing));
    }

    private void adminDecides(Long applicantId, String decision) throws Exception {
        mvc.perform(as(post("/admin/applications/" + applicantId + "/decision")
                        .param("decision", decision)
                        .with(csrf()), "admin@example.com"))
                .andExpect(redirectedUrl("/admin/applications/" + applicantId));
    }

    private Applicant reload(Long id) {
        return applicants.findById(id).orElseThrow();
    }

    // ---------- the whole workflow ----------

    @Test
    void applicantIsAdmittedAfterTheFullWorkflow() throws Exception {
        // 1. the applicant applies with a pdf
        Long id = apply("admit.me@example.com", pdf("cv.pdf"));
        Applicant applicant = reload(id);
        assertEquals(ApplicationStatus.SUBMITTED, applicant.getStatus());
        assertNotNull(applicant.getSubmittedAt());
        assertEquals(1, applicant.getApplicantFiles().size());
        assertEquals("cv.pdf", applicant.getApplicantFiles().get(0).getFileName());

        // 2. the admin sees it on the dashboard and routes it to Turing
        mvc.perform(as(get("/admin"), "admin@example.com"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("admit.me@example.com")));
        routeToTuring(id);
        applicant = reload(id);
        assertEquals(ApplicationStatus.SENT_TO_PROFESSORS, applicant.getStatus());
        assertEquals(idOf("turing@example.com"), applicant.getAssignedProfessor().getId());
        verify(mailSenderService).sendNotificationOfAssignment(any(Professor.class));

        // 3. Turing opens the application and recommends funding
        Long turing = idOf("turing@example.com");
        mvc.perform(as(get("/evaluations/" + turing + "/" + id), "turing@example.com"))
                .andExpect(status().isOk())
                .andExpect(view().name("applicant-review/review-applicant"))
                .andExpect(content().string(containsString("Workflow Tester")));
        turingGivesVerdict(id, "RECOMMEND_WITH_FUNDING");
        applicant = reload(id);
        assertEquals(ApplicationStatus.RECOMMEND_WITH_FUNDING, applicant.getStatus());
        List<Evaluation> history = evaluations.findByApplicantOrderBySubmittedAtDesc(applicant);
        assertEquals(1, history.size());
        assertEquals(ApplicationStatus.RECOMMEND_WITH_FUNDING, history.get(0).getAssessment());
        assertEquals("turing@example.com", history.get(0).getProfessor().getEmail());
        verify(mailSenderService).sendStatusUpdateFromProf(any(Applicant.class));

        // 4. the admin sees the recommendation in the decisions list and admits the applicant
        mvc.perform(as(get("/admin/applications"), "admin@example.com"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Workflow Tester")))
                .andExpect(content().string(containsString("RECOMMEND_WITH_FUNDING")));
        mvc.perform(as(get("/admin/applications/" + id), "admin@example.com"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("RECOMMEND_WITH_FUNDING")))
                .andExpect(content().string(containsString("PENDING")));
        adminDecides(id, "ADMIT");
        applicant = reload(id);
        assertEquals(FinalDecision.ADMIT, applicant.getFinalDecision());
        assertEquals(ApplicationStatus.DECIDED, applicant.getStatus());
        verify(mailSenderService).sendStatusUpdateFinalDecision(any(Applicant.class));

        // 5. the decision shows on the detail page
        mvc.perform(as(get("/admin/applications/" + id), "admin@example.com"))
                .andExpect(content().string(containsString("ADMIT")));
    }

    @Test
    void applicantIsRejectedAfterTheProfessorDoesNotRecommend() throws Exception {
        Long id = apply("reject.me@example.com");
        routeToTuring(id);
        turingGivesVerdict(id, "DONT_RECOMMEND");
        assertEquals(ApplicationStatus.DONT_RECOMMEND, reload(id).getStatus());

        adminDecides(id, "REJECT");

        Applicant applicant = reload(id);
        assertEquals(FinalDecision.REJECT, applicant.getFinalDecision());
        assertEquals(ApplicationStatus.DECIDED, applicant.getStatus());
        verify(mailSenderService).sendStatusUpdateFinalDecision(any(Applicant.class));
    }

    @Test
    void decidedApplicationCannotBeRoutedAgain() throws Exception {
        Long id = apply("decided@example.com");
        routeToTuring(id);
        turingGivesVerdict(id, "RECOMMEND_NO_FUNDING");
        adminDecides(id, "ADMIT");

        routeToTuring(id);

        assertEquals(ApplicationStatus.DECIDED, reload(id).getStatus());
        verify(mailSenderService, times(1)).sendNotificationOfAssignment(any(Professor.class));
    }

    @Test
    void adminCanRouteSeveralApplicationsAtOnce() throws Exception {
        Long first = apply("bulk.one@example.com");
        Long second = apply("bulk.two@example.com");

        mvc.perform(as(post("/admin/applications/route")
                        .param("applicationIds", first.toString(), second.toString())
                        .param("professorId", idOf("euler@example.com").toString())
                        .with(csrf()), "admin@example.com"))
                .andExpect(redirectedUrl("/admin"));

        assertEquals(ApplicationStatus.SENT_TO_PROFESSORS, reload(first).getStatus());
        assertEquals(ApplicationStatus.SENT_TO_PROFESSORS, reload(second).getStatus());
        assertEquals("euler@example.com", reload(first).getAssignedProfessor().getEmail());
        assertEquals("euler@example.com", reload(second).getAssignedProfessor().getEmail());
        verify(mailSenderService, times(2)).sendNotificationOfAssignment(any(Professor.class));
    }

    // ---------- who may act on an application ----------

    @Test
    void anotherProfessorCannotGiveAVerdict() throws Exception {
        Long id = apply("not.yours@example.com");
        routeToTuring(id);

        mvc.perform(as(post("/evaluations/" + idOf("euler@example.com") + "/" + id)
                        .param("decision", "DONT_RECOMMEND")
                        .with(csrf()), "euler@example.com"))
                .andExpect(status().isForbidden());

        assertEquals(ApplicationStatus.SENT_TO_PROFESSORS, reload(id).getStatus());
        assertTrue(evaluations.findByApplicantOrderBySubmittedAtDesc(reload(id)).isEmpty());
    }

    @Test
    void professorCannotOpenAnApplicationThatWasNotRoutedToThem() throws Exception {
        Long id = apply("hidden@example.com");

        mvc.perform(as(get("/evaluations/" + idOf("turing@example.com") + "/" + id), "turing@example.com"))
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidVerdictChangesNothing() throws Exception {
        Long id = apply("bad.verdict@example.com");
        routeToTuring(id);

        turingGivesVerdict(id, "SUBMITTED");
        turingGivesVerdict(id, "NOT_A_STATUS");

        assertEquals(ApplicationStatus.SENT_TO_PROFESSORS, reload(id).getStatus());
        assertTrue(evaluations.findByApplicantOrderBySubmittedAtDesc(reload(id)).isEmpty());
    }

    @Test
    void unknownFinalDecisionIsIgnored() throws Exception {
        Long id = apply("maybe@example.com");
        routeToTuring(id);
        turingGivesVerdict(id, "RECOMMEND_NO_SUPERVISION");

        mvc.perform(as(post("/admin/applications/" + id + "/decision")
                        .param("decision", "MAYBE")
                        .with(csrf()), "admin@example.com"))
                .andExpect(redirectedUrl("/admin/applications"));

        assertNull(reload(id).getFinalDecision());
        assertEquals(ApplicationStatus.RECOMMEND_NO_SUPERVISION, reload(id).getStatus());
        verify(mailSenderService, never()).sendStatusUpdateFinalDecision(any());
    }

    @Test
    void unknownApplicantSendsTheAdminBackToTheList() throws Exception {
        mvc.perform(as(get("/admin/applications/999999"), "admin@example.com"))
                .andExpect(redirectedUrl("/admin/applications"));
    }

    // ---------- the application form ----------

    @Test
    void confirmationPageShowsTheApplicant() throws Exception {
        Long id = apply("confirm.me@example.com");

        mvc.perform(get("/apply/confirmation/" + id))
                .andExpect(status().isOk())
                .andExpect(view().name("confirmation"))
                .andExpect(content().string(containsString("confirm.me@example.com")));
    }

    @Test
    void confirmationPageForAnUnknownApplicantIsNotFound() throws Exception {
        mvc.perform(get("/apply/confirmation/999999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void secondApplicationWithTheSameEmailIsRejected() throws Exception {
        apply("twice@example.com");

        mvc.perform(multipart("/apply")
                        .param("fullName", "Second Try")
                        .param("email", "twice@example.com")
                        .param("desiredResearchField", "Robotics")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(view().name("apply"))
                .andExpect(model().attributeHasFieldErrors("form", "email"));

        assertEquals(1, applicants.findAll().stream()
                .filter(a -> "twice@example.com".equals(a.getEmail())).count());
    }

    @Test
    void formWithMissingFieldsShowsErrors() throws Exception {
        mvc.perform(multipart("/apply")
                        .param("fullName", "")
                        .param("email", "not-an-email")
                        .param("desiredResearchField", "")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(view().name("apply"))
                .andExpect(model().attributeHasFieldErrors("form", "fullName", "email", "desiredResearchField"));
    }

    @Test
    void onlyPdfFilesAreAccepted() throws Exception {
        MockMultipartFile text = new MockMultipartFile("files", "notes.txt", "text/plain", "hello".getBytes());

        mvc.perform(multipart("/apply")
                        .file(text)
                        .param("fullName", "Wrong Format")
                        .param("email", "wrong.format@example.com")
                        .param("desiredResearchField", "Robotics")
                        .with(csrf()))
                .andExpect(status().isOk())
                .andExpect(view().name("apply"))
                .andExpect(model().attributeHasFieldErrors("form", "files"));

        assertTrue(applicants.findByEmail("wrong.format@example.com").isEmpty());
    }

    @Test
    void applicationIsRefusedAfterTheDeadline() throws Exception {
        LocalDateTime original = deadlineService.getApplicationDeadline();
        ReflectionTestUtils.setField(deadlineService, "applicationDeadline", LocalDateTime.now().minusDays(1));
        try {
            mvc.perform(multipart("/apply")
                            .param("fullName", "Too Late")
                            .param("email", "too.late@example.com")
                            .param("desiredResearchField", "Robotics")
                            .with(csrf()))
                    .andExpect(status().isOk())
                    .andExpect(view().name("apply"))
                    .andExpect(model().attributeExists("error"));
        } finally {
            ReflectionTestUtils.setField(deadlineService, "applicationDeadline", original);
        }

        assertTrue(applicants.findByEmail("too.late@example.com").isEmpty());
    }

    @Test
    void verdictIsRefusedAfterTheEvaluationDeadline() throws Exception {
        Long id = apply("late.verdict@example.com");
        routeToTuring(id);
        Long turing = idOf("turing@example.com");

        LocalDateTime original = deadlineService.getEvaluationDeadline();
        ReflectionTestUtils.setField(deadlineService, "evaluationDeadline", LocalDateTime.now().minusDays(1));
        try {
            mvc.perform(as(post("/evaluations/" + turing + "/" + id)
                            .param("decision", "RECOMMEND_WITH_FUNDING")
                            .with(csrf()), "turing@example.com"))
                    .andExpect(redirectedUrl("/evaluations/" + turing))
                    .andExpect(flash().attributeExists("error"));
        } finally {
            ReflectionTestUtils.setField(deadlineService, "evaluationDeadline", original);
        }

        assertEquals(ApplicationStatus.SENT_TO_PROFESSORS, reload(id).getStatus());
        assertTrue(evaluations.findByApplicantOrderBySubmittedAtDesc(reload(id)).isEmpty());
    }

    // ---------- dashboard filters ----------

    @Test
    void dashboardFiltersTheNewApplicationByStatus() throws Exception {
        Long id = apply("filter.me@example.com");
        routeToTuring(id);

        mvc.perform(as(get("/admin").param("status", "SENT_TO_PROFESSORS"), "admin@example.com"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("filter.me@example.com")));
        mvc.perform(as(get("/admin").param("status", "DECIDED"), "admin@example.com"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("filter.me@example.com"))));
    }

    @Test
    void dashboardFiltersByPreferredProfessor() throws Exception {
        apply("prefers.turing@example.com");

        mvc.perform(as(get("/admin").param("preferred", idOf("turing@example.com").toString()),
                        "admin@example.com"))
                .andExpect(content().string(containsString("prefers.turing@example.com")));
        mvc.perform(as(get("/admin").param("preferred", idOf("euler@example.com").toString()),
                        "admin@example.com"))
                .andExpect(content().string(not(containsString("prefers.turing@example.com"))));
    }

    // ---------- applicant files ----------

    @Test
    void assignedProfessorCanDownloadTheApplicantsPdf() throws Exception {
        Long id = apply("has.file@example.com", pdf("transcript.pdf"));
        routeToTuring(id);
        Long fileId = reload(id).getApplicantFiles().get(0).getId();
        Long turing = idOf("turing@example.com");

        mvc.perform(as(get("/professors/" + turing + "/applicants/" + id + "/files/" + fileId),
                        "turing@example.com"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andExpect(content().bytes(PDF_BYTES));
    }

    @Test
    void otherProfessorsCannotDownloadTheApplicantsPdf() throws Exception {
        Long id = apply("private.file@example.com", pdf("secret.pdf"));
        routeToTuring(id);
        Long fileId = reload(id).getApplicantFiles().get(0).getId();

        mvc.perform(as(get("/professors/" + idOf("euler@example.com") + "/applicants/" + id + "/files/" + fileId),
                        "euler@example.com"))
                .andExpect(status().isForbidden());
        mvc.perform(as(get("/professors/" + idOf("turing@example.com") + "/applicants/" + id + "/files/" + fileId),
                        "euler@example.com"))
                .andExpect(status().isForbidden());
    }
}