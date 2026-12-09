package com.example.demo.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;

import java.io.IOException;

public class RoleBasedLandingHandler implements AuthenticationSuccessHandler {

    @Override
    public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
                                        Authentication authentication) throws IOException {
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        boolean applicant = authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_APPLICANT"));
        String target = admin ? "/admin" : applicant ? "/applicant/dashboard" : "/professor/applicants";
        response.sendRedirect(request.getContextPath() + target);
    }
}