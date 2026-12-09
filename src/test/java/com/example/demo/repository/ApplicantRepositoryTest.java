package com.example.demo.repository;

import com.example.demo.model.Applicant;
import com.example.demo.model.ApplicantFile;
import com.example.demo.model.ApplicationStatus;
import com.example.demo.model.Professor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
@Transactional
class ApplicantRepositoryTest {

    @Autowired
    ApplicantRepository applicants;

    @Autowired
    ProfessorRepository professors;

    private Applicant applicant(String email, ApplicationStatus status) {
        Applicant a = new Applicant();
        a.setFullName("Test " + email);
        a.setEmail(email);
        a.setDesiredResearchField("Robotics");
        a.setStatus(status);
        return a;
    }

    @Test
    void findByEmailReturnsTheApplicant() {
        applicants.save(applicant("a@example.com", ApplicationStatus.SUBMITTED));

        assertTrue(applicants.findByEmail("a@example.com").isPresent());
        assertEquals("a@example.com", applicants.findByEmail("a@example.com").get().getEmail());
    }

    @Test
    void findByEmailUnknownIsEmpty() {
        assertTrue(applicants.findByEmail("nobody@example.com").isEmpty());
    }

    @Test
    void findByStatusReturnsOnlyMatchingApplicants() {
        applicants.save(applicant("a@example.com", ApplicationStatus.SUBMITTED));
        applicants.save(applicant("b@example.com", ApplicationStatus.DONT_RECOMMEND));
        applicants.save(applicant("c@example.com", ApplicationStatus.DONT_RECOMMEND));

        List<Applicant> found = applicants.findByStatus(ApplicationStatus.DONT_RECOMMEND);

        assertEquals(2, found.size());
        assertTrue(found.stream().allMatch(a -> a.getStatus() == ApplicationStatus.DONT_RECOMMEND));
    }

    @Test
    void findByAssignedProfessorReturnsOnlyThatProfessorsApplicants() {
        Professor euler = professors.save(new Professor("Dr. Euler", "euler@example.com",
                new HashSet<>(Set.of("Graph Theory"))));
        Professor turing = professors.save(new Professor("Dr. Turing", "turing@example.com",
                new HashSet<>(Set.of("Computability"))));

        Applicant mine = applicant("mine@example.com", ApplicationStatus.SUBMITTED);
        mine.assignTo(euler);
        Applicant other = applicant("other@example.com", ApplicationStatus.SUBMITTED);
        other.assignTo(turing);
        applicants.save(mine);
        applicants.save(other);

        List<Applicant> found = applicants.findByAssignedProfessor(euler);

        assertEquals(1, found.size());
        assertEquals("mine@example.com", found.get(0).getEmail());
    }

    @Test
    void savesApplicantFiles(){
        Applicant a = applicant("test@example.org", ApplicationStatus.SUBMITTED);
        a.addApplicantFile(new ApplicantFile("test.txt", "xyz".getBytes(StandardCharsets.UTF_8)));
        a = applicants.save(a);
        assertFalse(a.getApplicantFiles().isEmpty());
    }
    @Test
    void searchMatchesNameOrEmailIgnoringCase() {
        Applicant alice = applicant("alice@searchtest.com", ApplicationStatus.SUBMITTED);
        alice.setFullName("Alice Smith");
        Applicant bob = applicant("bob@other.org", ApplicationStatus.SUBMITTED);
        bob.setFullName("Bob Jones");
        applicants.saveAll(List.of(alice, bob));

        List<Applicant> byName = applicants
                .findByFullNameContainingIgnoreCaseOrEmailContainingIgnoreCase("ALICE", "ALICE", Sort.unsorted());
        assertEquals(1, byName.size());
        assertEquals("alice@searchtest.com", byName.get(0).getEmail());

        List<Applicant> byEmail = applicants
                .findByFullNameContainingIgnoreCaseOrEmailContainingIgnoreCase("other.org", "other.org", Sort.unsorted());
        assertEquals(1, byEmail.size());
        assertEquals("Bob Jones", byEmail.get(0).getFullName());
    }

    @Test
    void searchResultsCanBeSortedByName() {
        Applicant zed = applicant("zed@sorttest.org", ApplicationStatus.SUBMITTED);
        zed.setFullName("Zed Last");
        Applicant amy = applicant("amy@sorttest.org", ApplicationStatus.SUBMITTED);
        amy.setFullName("Amy First");
        applicants.saveAll(List.of(zed, amy));

        List<Applicant> result = applicants
                .findByFullNameContainingIgnoreCaseOrEmailContainingIgnoreCase(
                        "sorttest", "sorttest", Sort.by("fullName").ascending());

        assertEquals(2, result.size());
        assertEquals("Amy First", result.get(0).getFullName());
        assertEquals("Zed Last", result.get(1).getFullName());
    }
    @Test
    void sortingByNameIgnoresUpperAndLowerCase() {
        Applicant first = applicant("first@casetest.org", ApplicationStatus.SUBMITTED);
        first.setFullName("alice lowercase");
        Applicant second = applicant("second@casetest.org", ApplicationStatus.SUBMITTED);
        second.setFullName("Bob Uppercase");
        Applicant third = applicant("third@casetest.org", ApplicationStatus.SUBMITTED);
        third.setFullName("carol lowercase");
        applicants.saveAll(List.of(third, second, first));

        List<Applicant> result = applicants
                .findByFullNameContainingIgnoreCaseOrEmailContainingIgnoreCase(
                        "casetest", "casetest", Sort.by(Sort.Order.asc("fullName").ignoreCase()));

        assertEquals("alice lowercase", result.get(0).getFullName());
        assertEquals("Bob Uppercase", result.get(1).getFullName());
        assertEquals("carol lowercase", result.get(2).getFullName());
    }
}