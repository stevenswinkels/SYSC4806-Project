package com.example.demo.controller;

import com.example.demo.dto.ProfDTO;
import com.example.demo.services.ProfessorService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.multipart.MultipartFile;

import com.example.demo.model.Professor;

@Controller
@RequestMapping("/professor")
public class ProfessorProfileController {

    private final ProfessorService professorService;

    public ProfessorProfileController(ProfessorService professorService) {
        this.professorService = professorService;
    }

    // Display form to edit professor profile
    @PreAuthorize("hasRole('ADMIN') or (hasRole('PROFESSOR') and @professorAccess.isCurrentProfessor(authentication, #id))")
    @GetMapping("/{id}/profile/edit")
    public String showEditProfileForm(@PathVariable("id") Long id, Model model, Authentication authentication) {
        ProfDTO profDTO = professorService.getProfessorById(id);
        model.addAttribute("professor", profDTO);
        model.addAttribute("profilePictureUrl",
                profDTO.isHasUploadedProfilePicture()
                        ? "/professor/" + id + "/profile-picture"
                        : profDTO.getProfilePicture());
        return "professor/edit-profile";
    }

    // Process profile submission
    @PreAuthorize("hasRole('ADMIN') or (hasRole('PROFESSOR') and @professorAccess.isCurrentProfessor(authentication, #id))")
    @PostMapping("/{id}/profile/edit")
    public String updateProfile(@PathVariable("id") Long id,
                                @ModelAttribute("professor") ProfDTO profDTO,
                                @RequestParam(value = "profileImage", required = false) MultipartFile profileImage,
                                Authentication authentication) {
        boolean admin = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
        try {
            if (admin) {
                profDTO.setProfilePicture(null);
                professorService.updateProfessorProfile(id, profDTO);
            } else if (profileImage == null || profileImage.isEmpty()) {
                professorService.updateProfessorProfile(id, profDTO);
            } else {
                professorService.updateProfessorProfile(id, profDTO, profileImage);
            }
        } catch (IllegalArgumentException e) {
            return "redirect:/professor/" + id + "/profile/edit?error=" + java.net.URLEncoder.encode(e.getMessage(), java.nio.charset.StandardCharsets.UTF_8);
        }
        return "redirect:/professor/" + id + "/profile/edit?success";
    }

    @PreAuthorize("hasRole('PROFESSOR') and @professorAccess.isCurrentProfessor(authentication, #id)")
    @GetMapping("/{id}/profile-picture")
    public ResponseEntity<byte[]> getProfilePicture(@PathVariable("id") Long id) {
        ProfDTO professor = professorService.getProfessorById(id);
        if (!professor.isHasUploadedProfilePicture()) {
            return ResponseEntity.notFound().build();
        }
        return professorService.getUploadedProfilePicture(id)
                .map(picture -> ResponseEntity.ok()
                        .contentType(MediaType.parseMediaType(picture.contentType()))
                        .body(picture.bytes()))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    // Display creation form
    @GetMapping("/create")
    public String showCreateProfileForm(Model model) {
        model.addAttribute("professor", new ProfDTO());
        return "professor/create-profile";
    }

    // Process creation submission
    @PostMapping("/create")
    public String createProfile(@ModelAttribute("professor") ProfDTO profDTO, Model model) {
        try {
            ProfDTO createdProf = professorService.createProfessor(profDTO);
            return "redirect:/professor/" + createdProf.getId() + "/profile/edit?created";
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
            return "professor/create-profile";
        }
    }
}