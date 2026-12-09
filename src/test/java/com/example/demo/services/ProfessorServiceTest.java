package com.example.demo.services;

import com.example.demo.model.Role;
import com.example.demo.model.UserAccount;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.services.ProfessorService;
import com.example.demo.dto.ProfDTO;
import com.example.demo.model.Professor;
import com.example.demo.repository.ProfessorRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class ProfessorServiceTest {

    @Autowired
    private ProfessorService professorService;

    @Autowired
    private ProfessorRepository professorRepository;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void testUpdateProfessorResearchFields() {
       Professor prof = new Professor("Dr. Jones", "jones@univ.edu", new HashSet<>(Set.of("Algorithms")));
        prof = professorRepository.save(prof);

        ProfDTO updateDto = new ProfDTO(prof);
        updateDto.setResearchFields(new HashSet<>(Set.of("Algorithms", "Machine Learning")));

        professorService.updateProfessorProfile(prof.getId(), updateDto);

        Professor updatedProf = professorRepository.findById(prof.getId()).orElseThrow();
        assertEquals(2, updatedProf.getResearchFields().size());
        assertTrue(updatedProf.getResearchFields().contains("Machine Learning"));
    }

    @Test
    void createProfessorAlsoCreatesLoginAccount() {
        ProfDTO dto = new ProfDTO();
        dto.setName("Dr. New");
        dto.setEmail("New.Prof@univ.edu");
        dto.setResearchFields(Set.of("Databases"));
        dto.setInitialPassword("secret123");

        ProfDTO created = professorService.createProfessor(dto);

        UserAccount account = userAccountRepository.findByEmail("new.prof@univ.edu").orElseThrow();
        assertEquals(Role.PROFESSOR, account.getRole());
        assertEquals(created.getId(), account.getProfessor().getId());
        assertNotEquals("secret123", account.getPasswordHash());
        assertTrue(passwordEncoder.matches("secret123", account.getPasswordHash()));
    }

    @Test
    void createProfessorRejectsDuplicateEmail() {
        ProfDTO dto = new ProfDTO();
        dto.setName("Dr. One");
        dto.setEmail("dup@univ.edu");
        dto.setInitialPassword("secret123");
        professorService.createProfessor(dto);

        ProfDTO again = new ProfDTO();
        again.setName("Dr. Two");
        again.setEmail("DUP@univ.edu");
        again.setInitialPassword("secret123");

        assertThrows(IllegalArgumentException.class, () -> professorService.createProfessor(again));
    }

    @Test
    void createProfessorRejectsShortPassword() {
        ProfDTO dto = new ProfDTO();
        dto.setName("Dr. Short");
        dto.setEmail("short@univ.edu");
        dto.setInitialPassword("abc");

        assertThrows(IllegalArgumentException.class, () -> professorService.createProfessor(dto));
        assertTrue(userAccountRepository.findByEmail("short@univ.edu").isEmpty());
    }
}