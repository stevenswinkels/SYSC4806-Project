package com.example.demo.controller;

import com.example.demo.model.Applicant;
import com.example.demo.model.ApplicationStatus;
import com.example.demo.model.Professor;
import com.example.demo.repository.ApplicantRepository;
import com.example.demo.repository.ProfessorRepository;
import com.example.demo.services.MailSenderService;
import com.example.demo.services.ProfessorAccess;
import com.example.demo.services.DeadlineService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.data.domain.Sort;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.junit.Assert.assertNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;

@WebMvcTest(AdminController.class)
@AutoConfigureMockMvc(addFilters = false)
class AdminControllerTest {

    @Autowired
    MockMvc mvc;

    @MockBean
    ApplicantRepository applicantRepository;

    @MockBean
    ProfessorRepository professorRepository;

    @MockBean
    MailSenderService mailSenderService;

    @MockBean
    ProfessorAccess professorAccess;

    @MockBean
    DeadlineService deadlineService;

    Professor professor;

    Applicant john;

    Applicant jane;

    @BeforeEach
    void setup() {
        professor = new Professor("prof name", "prof@example.org", new HashSet<>(Set.of("Robotics")));
        ReflectionTestUtils.setField(professor, "id", 1L);

        john = new Applicant();
        john.setId(1L);
        john.setFullName("John Doe");
        john.setEmail("john@example.org");
        john.setDesiredResearchField("Robotics");

        jane = new Applicant();
        jane.setId(2L);
        jane.setFullName("Jane Roe");
        jane.setEmail("jane@example.org");
        jane.setDesiredResearchField("Number Theory");

        when(applicantRepository.findAll()).thenReturn(List.of(john, jane));
        when(professorRepository.findAll()).thenReturn(List.of(professor));
        when(deadlineService.getApplicationDeadline()).thenReturn(LocalDateTime.of(2026, 12, 31, 23, 59));
        when(deadlineService.getEvaluationDeadline()).thenReturn(LocalDateTime.of(2027, 1, 31, 23, 59));
    }

    @Test
    void dashboardListsApplications() throws Exception {
        mvc.perform(get("/admin")).andExpect(status().isOk())
                .andExpect(view().name("admin/dashboard"))
                .andExpect(content().string(containsString("John Doe")))
                .andExpect(content().string(containsString("Jane Roe")))
                .andExpect(content().string(containsString("prof name")))
                .andExpect(content().string(containsString("class=\"button\" href=\"/professor/create\"")))
                .andExpect(content().string(containsString("class=\"button\" href=\"/admin\"")))
                .andExpect(content().string(containsString(">Clear</a>")));
    }

    @Test
    void dashboardFiltersByResearchField() throws Exception {
        mvc.perform(get("/admin").param("field", "robot")).andExpect(status().isOk())
                .andExpect(content().string(containsString("John Doe")))
                .andExpect(content().string(not(containsString("Jane Roe"))));
    }

    @Test
    void routeAssignsProfessor() throws Exception {
        when(applicantRepository.findById(1L)).thenReturn(Optional.of(john));
        when(professorRepository.findById(Long.valueOf(1L))).thenReturn(Optional.of(professor));

        mvc.perform(post("/admin/applications/1/route").param("professorId", "1"))
                .andExpect(redirectedUrl("/admin"));

        assertEquals(professor, john.getAssignedProfessor());
        assertEquals(ApplicationStatus.SENT_TO_PROFESSORS, john.getStatus());
        verify(applicantRepository).save(john);
        verify(mailSenderService).sendNotificationOfAssignment(professor);
    }

    @Test
    void routeIgnoresDecidedApplication() throws Exception {
        john.setStatus(ApplicationStatus.DECIDED);
        when(applicantRepository.findById(1L)).thenReturn(Optional.of(john));
        when(professorRepository.findById(Long.valueOf(1L))).thenReturn(Optional.of(professor));

        mvc.perform(post("/admin/applications/1/route").param("professorId", "1"))
                .andExpect(redirectedUrl("/admin"));

        assertEquals(ApplicationStatus.DECIDED, john.getStatus());
        assertNull(john.getAssignedProfessor());
        verify(applicantRepository, never()).save(john);
        verify(mailSenderService, never()).sendNotificationOfAssignment(professor);
    }

    @Test
    void dashboardFiltersByPreferredProfessor() throws Exception {
        john.setPreferredProfessors(List.of(professor));

        mvc.perform(get("/admin").param("preferred", "1")).andExpect(status().isOk())
                .andExpect(content().string(containsString("John Doe")))
                .andExpect(content().string(not(containsString("Jane Roe"))));
    }

    @Test
    void dashboardFiltersByStatus() throws Exception {
        jane.setStatus(ApplicationStatus.DECIDED);

        mvc.perform(get("/admin").param("status", "DECIDED")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Jane Roe")))
                .andExpect(content().string(not(containsString("John Doe"))));
    }

    @Test
    void routeSelectedAssignsProfessorAndNotifiesForEach() throws Exception {
        when(applicantRepository.findById(1L)).thenReturn(Optional.of(john));
        when(applicantRepository.findById(2L)).thenReturn(Optional.of(jane));
        when(professorRepository.findById(Long.valueOf(1L))).thenReturn(Optional.of(professor));

        mvc.perform(post("/admin/applications/route")
                        .param("applicationIds", "1", "2")
                        .param("professorId", "1"))
                .andExpect(redirectedUrl("/admin"));

        assertEquals(professor, john.getAssignedProfessor());
        assertEquals(professor, jane.getAssignedProfessor());
        assertEquals(ApplicationStatus.SENT_TO_PROFESSORS, john.getStatus());
        assertEquals(ApplicationStatus.SENT_TO_PROFESSORS, jane.getStatus());
        verify(mailSenderService, times(2)).sendNotificationOfAssignment(professor);
    }

    @Test
    void routeSelectedSkipsDecidedAndUnknownApplications() throws Exception {
        john.setStatus(ApplicationStatus.DECIDED);
        when(applicantRepository.findById(1L)).thenReturn(Optional.of(john));
        when(applicantRepository.findById(99L)).thenReturn(Optional.empty());
        when(professorRepository.findById(Long.valueOf(1L))).thenReturn(Optional.of(professor));

        mvc.perform(post("/admin/applications/route")
                        .param("applicationIds", "1", "99")
                        .param("professorId", "1"))
                .andExpect(redirectedUrl("/admin"));

        assertNull(john.getAssignedProfessor());
        assertEquals(ApplicationStatus.DECIDED, john.getStatus());
        verify(applicantRepository, never()).save(any());
        verify(mailSenderService, never()).sendNotificationOfAssignment(any());
    }

    @Test
    void deadlinesPageShowsBothDeadlines() throws Exception {
        mvc.perform(get("/admin/deadlines")).andExpect(status().isOk())
                .andExpect(view().name("admin/deadlines"))
                .andExpect(content().string(containsString("Applications currently close December 31, 2026 11:59 PM")))
                .andExpect(content().string(containsString("Professor evaluations currently close January 31, 2027 11:59 PM")))
                .andExpect(content().string(containsString("Save application deadline")))
                .andExpect(content().string(containsString("Save evaluation deadline")));
    }

    @Test
    void setApplicationDeadlineSavesAndRedirects() throws Exception {
        mvc.perform(post("/admin/deadlines/application").param("deadline", "2027-01-15T17:00"))
                .andExpect(redirectedUrl("/admin/deadlines"));

        verify(deadlineService).setApplicationDeadline(any(), any());
    }

    @Test
    void rejectedApplicationDeadlineShowsError() throws Exception {
        doThrow(new IllegalArgumentException("The application deadline must be in the future"))
                .when(deadlineService).setApplicationDeadline(any(), any());

        mvc.perform(post("/admin/deadlines/application").param("deadline", "2020-01-01T09:00"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/deadlines"))
                .andExpect(content().string(containsString("The application deadline must be in the future")));
    }

    @Test
    void setEvaluationDeadlineSavesAndRedirects() throws Exception {
        mvc.perform(post("/admin/deadlines/evaluation").param("deadline", "2027-02-28T12:30"))
                .andExpect(redirectedUrl("/admin/deadlines"));

        verify(deadlineService).setEvaluationDeadline(any(), any());
    }

    @Test
    void rejectedEvaluationDeadlineShowsError() throws Exception {
        doThrow(new IllegalArgumentException("The evaluation deadline must be after the application deadline"))
                .when(deadlineService).setEvaluationDeadline(any(), any());

        mvc.perform(post("/admin/deadlines/evaluation").param("deadline", "2026-12-15T12:00"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/deadlines"))
                .andExpect(content().string(containsString("The evaluation deadline must be after the application deadline")));
    }

    @Test
    void dashboardShowsDeadlinesAndLinksToDeadlinesPage() throws Exception {
        mvc.perform(get("/admin")).andExpect(status().isOk())
                .andExpect(content().string(containsString("Application deadline: December 31, 2026 11:59 PM")))
                .andExpect(content().string(containsString("Evaluation deadline: January 31, 2027 11:59 PM")))
                .andExpect(content().string(containsString(">Set deadlines</a>")));
    }

    @Test
    void dashboardSearchesByNameOrEmail() throws Exception {
        when(applicantRepository.findByFullNameContainingIgnoreCaseOrEmailContainingIgnoreCase(
                "john", "john", Sort.unsorted())).thenReturn(List.of(john));

        mvc.perform(get("/admin").param("q", "john")).andExpect(status().isOk())
                .andExpect(content().string(containsString("John Doe")))
                .andExpect(content().string(not(containsString("Jane Roe"))));
    }

    @Test
    void dashboardSortsByName() throws Exception {
        when(applicantRepository.findAll(Sort.by(Sort.Order.asc("fullName").ignoreCase()))).thenReturn(List.of(jane, john));
        mvc.perform(get("/admin").param("sort", "name")).andExpect(status().isOk())
                .andExpect(model().attribute("applications", List.of(jane, john)))
                .andExpect(model().attribute("selectedSort", "name"));
    }

    @Test
    void dashboardSortsNewestFirst() throws Exception {
        when(applicantRepository.findAll(Sort.by(Sort.Direction.DESC, "submittedAt")))
                .thenReturn(List.of(jane, john));

        mvc.perform(get("/admin").param("sort", "newest")).andExpect(status().isOk())
                .andExpect(model().attribute("applications", List.of(jane, john)));
    }

    @Test
    void dashboardIgnoresUnknownSort() throws Exception {
        mvc.perform(get("/admin").param("sort", "password")).andExpect(status().isOk())
                .andExpect(content().string(containsString("John Doe")));

        verify(applicantRepository).findAll();
    }
}
