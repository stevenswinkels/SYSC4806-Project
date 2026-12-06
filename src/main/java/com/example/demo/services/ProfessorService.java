package com.example.demo.services;

import com.example.demo.dto.ProfDTO;
import com.example.demo.model.Professor;
import com.example.demo.model.Role;
import com.example.demo.model.UserAccount;
import com.example.demo.repository.ProfessorRepository;
import com.example.demo.repository.UserAccountRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;

@Service
public class ProfessorService {

    @Autowired
    private ProfessorRepository professorRepository;

    @Autowired
    private UserAccountRepository userAccountRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    public ProfDTO getProfessorById(Long id) {
        Professor prof = professorRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Invalid professor ID: " + id));
        return new ProfDTO(prof);
    }

    public void updateProfessorProfile(Long id, ProfDTO profDTO) {
        Professor prof = professorRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Invalid professor ID: " + id));

        prof.setName(profDTO.getName());
        prof.setEmail(profDTO.getEmail());
        prof.setResearchFields(profDTO.getResearchFields());

        professorRepository.save(prof);
    }

    @Transactional
    public ProfDTO createProfessor(ProfDTO profDTO) {
        if (profDTO.getEmail() == null || profDTO.getEmail().isBlank()) {
            throw new IllegalArgumentException("Email is required.");
        }
        String password = profDTO.getInitialPassword();
        if (password == null || password.length() < 8) {
            throw new IllegalArgumentException("Password must be at least 8 characters.");
        }
        String loginEmail = profDTO.getEmail().trim().toLowerCase();
        if (userAccountRepository.findByEmail(loginEmail).isPresent()) {
            throw new IllegalArgumentException("An account with this email already exists.");
        }

        Professor prof = new Professor(
                profDTO.getName(),
                profDTO.getEmail(),
                profDTO.getResearchFields() != null ? new HashSet<>(profDTO.getResearchFields()) : new HashSet<>()
        );
        Professor saved = professorRepository.save(prof);

        userAccountRepository.save(
                new UserAccount(loginEmail, passwordEncoder.encode(password), Role.PROFESSOR, saved));
        return new ProfDTO(saved);
    }
}