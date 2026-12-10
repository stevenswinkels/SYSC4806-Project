package com.example.demo.controller;

import com.example.demo.model.Applicant;
import com.example.demo.model.ApplicationStatus;
import com.example.demo.model.Professor;
import com.example.demo.repository.ApplicantRepository;
import com.example.demo.repository.ProfessorRepository;
import com.example.demo.services.DeadlineService;
import com.example.demo.services.MailSenderService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.util.List;

@Controller
public class AdminController {

    @Autowired
    private ApplicantRepository applicantRepository;

    @Autowired
    private ProfessorRepository professorRepository;

    @Autowired
    private MailSenderService mailSenderService;

    @Autowired
    private DeadlineService deadlineService;

    // list all applications, narrowed down by research field, preferred professor and status
    @GetMapping("/admin")
    String dashboard(@RequestParam(name = "q", required = false) String q,
                     @RequestParam(name = "sort", required = false) String sort,
                     @RequestParam(name = "field", required = false) String field,
                     @RequestParam(name = "preferred", required = false) Long preferred,
                     @RequestParam(name = "status", required = false) ApplicationStatus status,
                     Model model) {
        List<Applicant> applications = loadApplications(q, sort);
        if (field != null && !field.isBlank()) {
            applications = applications.stream()
                    .filter(a -> a.getDesiredResearchField().toLowerCase().contains(field.toLowerCase()))
                    .toList();
        }
        if (preferred != null) {
            applications = applications.stream()
                    .filter(a -> a.getPreferredProfessors().stream().anyMatch(p -> preferred.equals(p.getId())))
                    .toList();
        }
        if (status != null) {
            applications = applications.stream().filter(a -> a.getStatus() == status).toList();
        }
        model.addAttribute("applications", applications);
        model.addAttribute("professors", professorRepository.findAll());
        model.addAttribute("statuses", ApplicationStatus.values());
        model.addAttribute("selectedPreferred", preferred);
        model.addAttribute("selectedStatus", status);
        model.addAttribute("selectedSort", sort);
        addDeadlinesToModel(model);
        return "admin/dashboard";
    }

    // routes one application and emails the prof, only SUBMITTED applications can be routed
    private boolean routeApplication(Applicant applicant, Professor professor) {
        if (applicant.getStatus() != ApplicationStatus.SUBMITTED) {
            return false;
        }
        applicant.assignTo(professor);
        applicant.setStatus(ApplicationStatus.SENT_TO_PROFESSORS);
        applicantRepository.save(applicant);
        try {
            mailSenderService.sendNotificationOfAssignment(professor);
        } catch (Exception e) {
            // routing still counts if the email fails, e.g. no smtp server running locally
            System.out.println("could not email " + professor.getEmail() + ": " + e.getMessage());
        }
        return true;
    }

    // send the application to the chosen prof and email them about it
    @PostMapping("/admin/applications/{id}/route")
    String route(@PathVariable("id") Long id, @RequestParam("professorId") Long professorId) {
        Applicant applicant = applicantRepository.findById(id).orElse(null);
        Professor professor = professorRepository.findById(professorId).orElse(null);
        if (applicant != null && professor != null) {
            routeApplication(applicant, professor);
        }
        return "redirect:/admin";
    }

    // route all the selected applications to one prof
    @PostMapping("/admin/applications/route")
    String routeSelected(@RequestParam(name = "applicationIds", required = false) List<Long> applicationIds,
                         @RequestParam("professorId") Long professorId) {
        Professor professor = professorRepository.findById(professorId).orElse(null);
        if (professor != null && applicationIds != null) {
            for (Long id : applicationIds) {
                applicantRepository.findById(id).ifPresent(a -> routeApplication(a, professor));
            }
        }
        return "redirect:/admin";
    }

    // page for the admin to see and change the deadlines
    @GetMapping("/admin/deadlines")
    String deadlines(Model model) {
        addDeadlinesToModel(model);
        return "admin/deadlines";
    }

    // save the new application deadline, or show why it was rejected
    @PostMapping("/admin/deadlines/application")
    String setApplicationDeadline(@RequestParam(name = "deadline", required = false)
                                  @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime deadline,
                                  Model model,
                                  RedirectAttributes redirectAttributes) {
        try {
            deadlineService.setApplicationDeadline(deadline, LocalDateTime.now());
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            addDeadlinesToModel(model);
            return "admin/deadlines";
        }
        redirectAttributes.addFlashAttribute("message", "The application deadline was saved");
        return "redirect:/admin/deadlines";
    }

    // same for the evaluation deadline
    @PostMapping("/admin/deadlines/evaluation")
    String setEvaluationDeadline(@RequestParam(name = "deadline", required = false)
                                 @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime deadline,
                                 Model model,
                                 RedirectAttributes redirectAttributes) {
        try {
            deadlineService.setEvaluationDeadline(deadline, LocalDateTime.now());
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            addDeadlinesToModel(model);
            return "admin/deadlines";
        }
        redirectAttributes.addFlashAttribute("message", "The evaluation deadline was saved");
        return "redirect:/admin/deadlines";
    }

    // the deadlines page and the dashboard both show these
    private void addDeadlinesToModel(Model model) {
        model.addAttribute("applicationDeadline", deadlineService.getApplicationDeadline());
        model.addAttribute("evaluationDeadline", deadlineService.getEvaluationDeadline());
    }
    // search by name or email if the admin typed something, then apply the chosen order
    private List<Applicant> loadApplications(String q, String sort) {
        Sort order = sortFor(sort);
        if (q != null && !q.isBlank()) {
            String term = q.trim();
            return applicantRepository
                    .findByFullNameContainingIgnoreCaseOrEmailContainingIgnoreCase(term, term, order);
        }
        if (order.isSorted()) {
            return applicantRepository.findAll(order);
        }
        return applicantRepository.findAll();
    }

    // only these three choices are allowed, anything else means no sorting
    private Sort sortFor(String sort) {
        if (sort == null) {
            return Sort.unsorted();
        }
        return switch (sort) {
            case "newest" -> Sort.by(Sort.Direction.DESC, "submittedAt");
            case "name" -> Sort.by(Sort.Order.asc("fullName").ignoreCase());
            case "status" -> Sort.by("status");
            default -> Sort.unsorted();
        };
    }
}
