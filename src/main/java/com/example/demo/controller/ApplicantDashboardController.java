package com.example.demo.controller;

import com.example.demo.dto.ApplicantStatusDTO;
import com.example.demo.model.Applicant;
import com.example.demo.model.ApplicationStatus;
import com.example.demo.repository.ApplicantRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

import java.security.Principal;
import java.util.List;
import java.util.Arrays;
import java.util.Collections;

@Controller
public class ApplicantDashboardController {

    private static final List<String> STAGES = Collections.unmodifiableList(
            Arrays.asList("Submitted", "Under review", "Faculty evaluation", "Decision")
    );

    private final ApplicantRepository applicants;

    public ApplicantDashboardController(ApplicantRepository applicants) {
        this.applicants = applicants;
    }

    @GetMapping("/applicant/dashboard")
    public String dashboard(Principal principal, Model model) {
        // principal name is the account email; never take an id from the URL
        applicants.findByEmail(principal.getName())
                .ifPresent(a -> model.addAttribute("applicant", new ApplicantStatusDTO(a, stageOf(a))));
        model.addAttribute("stages", STAGES);
        return "applicant-dashboard";
    }
    /** Maps internal statuses (including professor recommendations) to what applicants may see. */
    private int stageOf(Applicant a) {
        if (a.getFinalDecision() != null) {
            return 3;
        }
        ApplicationStatus s = a.getStatus();
        if (s == null) {
            return 0;
        }
        switch (s) {
            case SUBMITTED:
                return 0;
            case UNDER_REVIEW:
                return 1;
            case SENT_TO_PROFESSORS:
            case DONT_RECOMMEND:
            case RECOMMEND_NO_SUPERVISION:
            case RECOMMEND_NO_FUNDING:
            case RECOMMEND_WITH_FUNDING:
                return 2;
            case DECIDED:
                return 3;
            default:
                return 0;
        }
    }
}