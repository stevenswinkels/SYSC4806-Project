package com.example.demo.services;

import com.example.demo.dto.SignupForm;
import com.example.demo.model.Role;
import com.example.demo.model.UserAccount;
import com.example.demo.repository.UserAccountRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ApplicantAccountService {

    private final UserAccountRepository accounts;
    private final PasswordEncoder encoder;

    public ApplicantAccountService(UserAccountRepository accounts, PasswordEncoder encoder) {
        this.accounts = accounts;
        this.encoder = encoder;
    }

    @Transactional
    public void register(SignupForm form) {
        // AccountUserDetailsService lowercases on login, so store it lowercased
        String email = form.getEmail().trim().toLowerCase();
        if (accounts.existsByEmail(email)) {
            throw new DuplicateAccountException("An account with this email already exists");
        }
        accounts.save(new UserAccount(email, encoder.encode(form.getPassword()), Role.APPLICANT, null));
    }
}