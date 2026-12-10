package com.example.demo.controller;

import com.example.demo.dto.SignupForm;
import com.example.demo.services.ApplicantAccountService;
import com.example.demo.services.DuplicateAccountException;
import com.example.demo.services.PasswordMismatchException;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
public class SignupController {

    private final ApplicantAccountService service;

    public SignupController(ApplicantAccountService service) {
        this.service = service;
    }

    @GetMapping("/signup")
    public String form(Model model) {
        model.addAttribute("form", new SignupForm());
        return "signup";
    }

    @PostMapping("/signup")
    public String submit(@Valid @ModelAttribute("form") SignupForm form, BindingResult result) {
        if (form.getPassword() != null && !form.getPassword().equals(form.getConfirmPassword())) {
            result.rejectValue("confirmPassword", "mismatch", "Passwords do not match");
        }
        if (result.hasErrors()) return "signup";
        try {
            service.register(form);
        } catch (PasswordMismatchException e) {
            result.rejectValue("confirmPassword", "mismatch", e.getMessage());
            return "signup";
        } catch (DuplicateAccountException e) {
            result.rejectValue("email", "duplicate", "An account with this email already exists");
            return "signup";
        }
        return "redirect:/login?registered";
    }
}