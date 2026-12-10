package com.example.demo.controller;

import com.example.demo.model.Professor;
import com.example.demo.repository.ApplicantRepository;
import com.example.demo.services.ProfessorAccess;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.ui.ExtendedModelMap;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AuthModelAdviceTest {

    private final ProfessorAccess professorAccess = mock(ProfessorAccess.class);
    private final ApplicantRepository applicantRepository = mock(ApplicantRepository.class);
    private final AuthModelAdvice advice = new AuthModelAdvice(professorAccess, applicantRepository);

    private Authentication as(String role) {
        return new UsernamePasswordAuthenticationToken("user", null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role)));
    }

    @Test
    void anonymousVisitorsAreNotSignedInAndHaveNoRoles() {
        assertFalse(advice.signedIn(null));
        assertFalse(advice.isAdmin(null));
        assertFalse(advice.isProfessor(null));
    }

    @Test
    void adminIsSignedInAndOnlyAdmin() {
        assertTrue(advice.signedIn(as("ADMIN")));
        assertTrue(advice.isAdmin(as("ADMIN")));
        assertFalse(advice.isProfessor(as("ADMIN")));
    }

    @Test
    void professorIsSignedInAndOnlyProfessor() {
        assertTrue(advice.signedIn(as("PROFESSOR")));
        assertTrue(advice.isProfessor(as("PROFESSOR")));
        assertFalse(advice.isAdmin(as("PROFESSOR")));
    }

    @Test
    void professorProfileMenuIncludesPictureAndAssignedReviewCount() {
        Professor professor = new Professor("Dr. Smith", "smith@example.com", new HashSet<>());
        org.springframework.test.util.ReflectionTestUtils.setField(professor, "id", 12L);
        Authentication authentication = new UsernamePasswordAuthenticationToken(
                "smith@example.com", null,
                List.of(new SimpleGrantedAuthority("ROLE_PROFESSOR")));
        when(professorAccess.currentProfessor(authentication)).thenReturn(Optional.of(professor));
        when(applicantRepository.countByAssignedProfessor(professor)).thenReturn(3L);
        ExtendedModelMap model = new ExtendedModelMap();

        advice.addProfileMenuAttributes(authentication, model);

        assertEquals(Professor.DEFAULT_PROFILE_PICTURE, model.get("headerProfilePicture"));
        assertEquals(12L, model.get("headerProfessorId"));
        assertEquals(3L, model.get("applicationsToReview"));
    }

    @Test
    void adminProfileMenuUsesStaticAvatarWithoutReviewCount() {
        ExtendedModelMap model = new ExtendedModelMap();

        advice.addProfileMenuAttributes(as("ADMIN"), model);

        assertEquals("/images/admin/admin-avatar.svg", model.get("headerProfilePicture"));
        assertEquals(0L, model.get("applicationsToReview"));
    }
}