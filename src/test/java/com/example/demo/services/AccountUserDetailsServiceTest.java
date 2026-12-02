package com.example.demo.services;

import com.example.demo.model.Role;
import com.example.demo.model.UserAccount;
import com.example.demo.repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AccountUserDetailsServiceTest {

    private final UserAccountRepository accounts = mock(UserAccountRepository.class);
    private final AccountUserDetailsService service = new AccountUserDetailsService(accounts);

    @Test
    void trimsAndNormalizesEmailAndMapsAccountCredentialsAndRole() {
        UserAccount account = new UserAccount("professor@example.com", "{noop}password",
                Role.PROFESSOR, null);
        when(accounts.findByEmail("professor@example.com")).thenReturn(Optional.of(account));

        UserDetails details = service.loadUserByUsername(" PROFESSOR@EXAMPLE.COM ");

        verify(accounts).findByEmail("professor@example.com");
        assertEquals("professor@example.com", details.getUsername());
        assertEquals("{noop}password", details.getPassword());
        assertEquals("ROLE_PROFESSOR", details.getAuthorities().iterator().next().getAuthority());
    }

    @Test
    void unknownEmailThrowsUsernameNotFoundException() {
        when(accounts.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class,
                () -> service.loadUserByUsername(" MISSING@example.com "));
        verify(accounts).findByEmail("missing@example.com");
    }
}
