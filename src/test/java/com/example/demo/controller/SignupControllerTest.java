package com.example.demo.controller;

import com.example.demo.services.ApplicantAccountService;
import com.example.demo.services.DuplicateAccountException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(SignupController.class)
@AutoConfigureMockMvc(addFilters = false)
class SignupControllerTest {

    @Autowired MockMvc mvc;
    @MockBean ApplicantAccountService accounts;

    @Test
    void showsTheSignupForm() throws Exception {
        mvc.perform(get("/signup"))
                .andExpect(status().isOk())
                .andExpect(view().name("signup"))
                .andExpect(model().attributeExists("form"));
    }

    @Test
    void aValidSignupRedirectsToLoginWithAMessage() throws Exception {
        mvc.perform(post("/signup")
                        .param("email", "jane@example.com")
                        .param("password", "correct-horse")
                        .param("confirmPassword", "correct-horse"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?registered"));
        verify(accounts).register(any());
    }

    @Test
    void mismatchedPasswordsAreRejectedBeforeAnythingIsSaved() throws Exception {
        mvc.perform(post("/signup")
                        .param("email", "jane@example.com")
                        .param("password", "correct-horse")
                        .param("confirmPassword", "different-one"))
                .andExpect(status().isOk())
                .andExpect(view().name("signup"))
                .andExpect(model().attributeHasFieldErrors("form", "confirmPassword"));
        verify(accounts, never()).register(any());
    }

    @Test
    void invalidInputShowsFieldErrors() throws Exception {
        mvc.perform(post("/signup")
                        .param("email", "not-an-email")
                        .param("password", "short")
                        .param("confirmPassword", "short"))
                .andExpect(status().isOk())
                .andExpect(model().attributeHasFieldErrors("form", "email", "password"));
        verify(accounts, never()).register(any());
    }

    @Test
    void anExistingEmailShowsAFieldError() throws Exception {
        doThrow(new DuplicateAccountException("jane@example.com")).when(accounts).register(any());

        mvc.perform(post("/signup")
                        .param("email", "jane@example.com")
                        .param("password", "correct-horse")
                        .param("confirmPassword", "correct-horse"))
                .andExpect(status().isOk())
                .andExpect(view().name("signup"))
                .andExpect(model().attributeHasFieldErrors("form", "email"));
    }
}