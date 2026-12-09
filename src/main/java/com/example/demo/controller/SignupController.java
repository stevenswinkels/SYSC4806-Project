package com.example.demo.controller;

import com.example.demo.dto.SignupForm;
import com.example.demo.services.ApplicantAccountService;
import com.example.demo.services.DuplicateAccountException;
import com.example.demo.services.PasswordMismatchException;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class SignupController {

    private final ApplicantAccountService service;

    public SignupController(ApplicantAccountService service) {
        this.service = service;
    }

    @GetMapping("/signup")
    public String form(Model model) {
        model.addAttribute("signupForm", new SignupForm());
        return "signup";
    }

    @PostMapping("/signup")
    public String submit(@Valid @ModelAttribute("signupForm") SignupForm form,
                         BindingResult result, RedirectAttributes redirect) {
        if (result.hasErrors()) return "signup";
        try {
            service.register(form);
        } catch (PasswordMismatchException e) {
            result.rejectValue("confirmPassword", "mismatch", e.getMessage());
            return "signup";
        } catch (DuplicateAccountException e) {
            result.rejectValue("email", "duplicate", e.getMessage());
            return "signup";
        }
        redirect.addFlashAttribute("registered", true);
        return "redirect:/login";
    }
}