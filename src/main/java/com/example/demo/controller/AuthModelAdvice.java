package com.example.demo.controller;

import com.example.demo.model.Professor;
import com.example.demo.services.ProfessorAccess;
import com.example.demo.repository.ApplicantRepository;
import org.springframework.ui.Model;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

@ControllerAdvice
public class AuthModelAdvice {
    private final ProfessorAccess professorAccess;
    private final ApplicantRepository applicantRepository;

    public AuthModelAdvice(ProfessorAccess professorAccess, ApplicantRepository applicantRepository) {
        this.professorAccess = professorAccess;
        this.applicantRepository = applicantRepository;
    }

    @ModelAttribute
    public void addProfileMenuAttributes(Authentication auth, Model model) {
        if (auth == null) {
            return;
        }

        if (hasRole(auth, "ROLE_ADMIN")) {
            model.addAttribute("headerProfilePicture", "/images/admin/admin-avatar.svg");
            model.addAttribute("applicationsToReview", 0L);
            return;
        }

        if (hasRole(auth, "ROLE_PROFESSOR")) {
            professorAccess.currentProfessor(auth).ifPresent(professor -> {
                model.addAttribute("headerProfilePicture", profilePictureUrl(professor));
                model.addAttribute("headerProfessorId", professor.getId());
                model.addAttribute("applicationsToReview",
                        applicantRepository.countByAssignedProfessor(professor));
            });
        }
    }

    @ModelAttribute("signedIn")
    public boolean signedIn(Authentication auth) {
        return auth != null;
    }

    @ModelAttribute("isAdmin")
    public boolean isAdmin(Authentication auth) {
        return hasRole(auth, "ROLE_ADMIN");
    }

    @ModelAttribute("isProfessor")
    public boolean isProfessor(Authentication auth) {
        return hasRole(auth, "ROLE_PROFESSOR");
    }

    @ModelAttribute("isApplicant")
    public boolean isApplicant(Authentication auth) {
        return hasRole(auth, "ROLE_APPLICANT");
    }

    private boolean hasRole(Authentication auth, String role) {
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals(role));
    }

    private String profilePictureUrl(Professor professor) {
        return professor.getUploadedProfilePicture() != null
                ? "/professor/" + professor.getId() + "/profile-picture"
                : professor.getProfilePicture();
    }
}