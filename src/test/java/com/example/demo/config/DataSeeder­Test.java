package com.example.demo.config;

import com.example.demo.model.Applicant;
import com.example.demo.model.ApplicationStatus;
import com.example.demo.model.Professor;
import com.example.demo.repository.ApplicantRepository;
import com.example.demo.repository.ProfessorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// plain unit test, the repositories are mocks so nothing depends on database ids
class DataSeederTest {

    private ProfessorRepository professors;
    private ApplicantRepository applicants;
    private DataSeeder seeder;

    @BeforeEach
    void setup() {
        professors = mock(ProfessorRepository.class);
        applicants = mock(ApplicantRepository.class);
        seeder = new DataSeeder(professors, applicants);
    }

    private Professor professor(String name) {
        return new Professor(name, name.toLowerCase().replace(' ', '.') + "@example.com",
                new HashSet<>(Set.of("Testing")));
    }

    @Test
    void seedsFourProfessorsWhenThereAreNone() {
        when(professors.count()).thenReturn(0L);
        when(applicants.count()).thenReturn(1L);

        seeder.run();

        ArgumentCaptor<Professor> saved = ArgumentCaptor.forClass(Professor.class);
        verify(professors, times(4)).save(saved.capture());
        List<String> emails = saved.getAllValues().stream().map(Professor::getEmail).toList();
        assertTrue(emails.containsAll(List.of(
                "noether@example.com", "turing@example.com", "lovelace@example.com", "euler@example.com")));
    }

    @Test
    void everySeededProfessorHasResearchFields() {
        when(professors.count()).thenReturn(0L);
        when(applicants.count()).thenReturn(1L);

        seeder.run();

        ArgumentCaptor<Professor> saved = ArgumentCaptor.forClass(Professor.class);
        verify(professors, times(4)).save(saved.capture());
        for (Professor p : saved.getAllValues()) {
            assertEquals(2, p.getResearchFields().size(), p.getName() + " should have two fields");
        }
    }

    @Test
    void doesNotSeedProfessorsWhenTheyAlreadyExist() {
        when(professors.count()).thenReturn(4L);
        when(applicants.count()).thenReturn(1L);

        seeder.run();

        verify(professors, never()).save(any());
    }

    @Test
    void seedsOneApplicantAssignedToTheFirstProfessor() {
        Professor first = professor("Dr. First");
        when(professors.count()).thenReturn(1L);
        when(applicants.count()).thenReturn(0L);
        when(professors.findById(1L)).thenReturn(Optional.of(first));
        when(professors.findAll()).thenReturn(List.of(first));

        seeder.run();

        ArgumentCaptor<Applicant> saved = ArgumentCaptor.forClass(Applicant.class);
        verify(applicants).save(saved.capture());
        Applicant applicant = saved.getValue();
        assertEquals("applicant@example.com", applicant.getEmail());
        assertEquals("Jimmy the Applicant", applicant.getFullName());
        assertNotNull(applicant.getSubmittedAt());
        assertEquals(ApplicationStatus.SUBMITTED, applicant.getStatus());
        assertSame(first, applicant.getAssignedProfessor());
        assertTrue(first.getAssignedApplicants().contains(applicant));
        verify(professors).save(first);
    }

    @Test
    void doesNotSeedAnApplicantWhenOneAlreadyExists() {
        when(professors.count()).thenReturn(1L);
        when(applicants.count()).thenReturn(3L);

        seeder.run();

        verify(applicants, never()).save(any());
    }

    @Test
    void doesNotSeedAnApplicantWhenTheFirstProfessorIsMissing() {
        when(professors.count()).thenReturn(1L);
        when(applicants.count()).thenReturn(0L);
        when(professors.findById(1L)).thenReturn(Optional.empty());

        seeder.run();

        verify(applicants, never()).save(any());
    }

    @Test
    void runningTwiceOnAFullDatabaseChangesNothing() {
        when(professors.count()).thenReturn(4L);
        when(applicants.count()).thenReturn(1L);

        seeder.run();
        seeder.run();

        verify(professors, never()).save(any());
        verify(applicants, never()).save(any());
    }
}