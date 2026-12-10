package com.example.demo.config;

import com.example.demo.model.Professor;
import com.example.demo.model.Role;
import com.example.demo.model.UserAccount;
import com.example.demo.repository.ProfessorRepository;
import com.example.demo.repository.UserAccountRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// plain unit test, the repositories and the password encoder are mocks
class AccountSeederTest {

    private UserAccountRepository accounts;
    private ProfessorRepository professors;
    private PasswordEncoder encoder;

    @BeforeEach
    void setup() {
        accounts = mock(UserAccountRepository.class);
        professors = mock(ProfessorRepository.class);
        encoder = mock(PasswordEncoder.class);
        // the "hash" is just the password with a prefix, so the tests can see which password was used
        when(encoder.encode(anyString())).thenAnswer(call -> "hash:" + call.getArgument(0));
    }

    private AccountSeeder seeder(String adminEmail, String adminPassword, String professorPassword) {
        return new AccountSeeder(accounts, professors, encoder, adminEmail, adminPassword, professorPassword);
    }

    private Professor professor(String name, String email) {
        return new Professor(name, email, new HashSet<>(Set.of("Testing")));
    }

    private List<UserAccount> savedAccounts(int expectedCount) {
        ArgumentCaptor<UserAccount> captor = ArgumentCaptor.forClass(UserAccount.class);
        verify(accounts, times(expectedCount)).save(captor.capture());
        return captor.getAllValues();
    }

    @Test
    void createsTheAdminAndOneAccountPerProfessor() {
        Professor one = professor("Dr. One", "One@Example.com");
        Professor two = professor("Dr. Two", "two@example.com");
        when(professors.findAll()).thenReturn(List.of(one, two));

        seeder("admin@example.com", "adminpw", "profpw").run();

        List<UserAccount> saved = savedAccounts(3);
        assertEquals("admin@example.com", saved.get(0).getEmail());
        assertEquals(Role.ADMIN, saved.get(0).getRole());
        assertNull(saved.get(0).getProfessor());
        assertEquals("hash:adminpw", saved.get(0).getPasswordHash());

        assertEquals("one@example.com", saved.get(1).getEmail());
        assertEquals(Role.PROFESSOR, saved.get(1).getRole());
        assertSame(one, saved.get(1).getProfessor());
        assertEquals("hash:profpw", saved.get(1).getPasswordHash());

        assertEquals("two@example.com", saved.get(2).getEmail());
        assertSame(two, saved.get(2).getProfessor());
    }

    @Test
    void adminEmailIsSavedInLowerCase() {
        seeder("Boss@Example.COM", "adminpw", "profpw").run();

        assertEquals("boss@example.com", savedAccounts(1).get(0).getEmail());
    }

    @Test
    void doesNothingWhenAccountsAlreadyExist() {
        when(accounts.count()).thenReturn(1L);
        when(professors.findAll()).thenReturn(List.of(professor("Dr. One", "one@example.com")));

        seeder("admin@example.com", "adminpw", "profpw").run();

        verify(accounts, never()).save(any());
        verify(encoder, never()).encode(anyString());
    }

    @Test
    void generatesAnAdminPasswordWhenNoneIsConfigured() {
        seeder("admin@example.com", "", "profpw").run();

        ArgumentCaptor<String> password = ArgumentCaptor.forClass(String.class);
        verify(encoder).encode(password.capture());
        assertEquals(12, password.getValue().length());
    }

    @Test
    void blankConfiguredPasswordCountsAsNotConfigured() {
        seeder("admin@example.com", "   ", "profpw").run();

        ArgumentCaptor<String> password = ArgumentCaptor.forClass(String.class);
        verify(encoder).encode(password.capture());
        assertEquals(12, password.getValue().length());
    }

    @Test
    void allProfessorsShareOneGeneratedPassword() {
        when(professors.findAll()).thenReturn(List.of(
                professor("Dr. One", "one@example.com"),
                professor("Dr. Two", "two@example.com")));

        seeder("admin@example.com", "adminpw", "").run();

        List<UserAccount> saved = savedAccounts(3);
        String first = saved.get(1).getPasswordHash();
        String second = saved.get(2).getPasswordHash();
        assertEquals(first, second);
        assertEquals("hash:".length() + 12, first.length());
    }

    @Test
    void generatedPasswordsAreDifferentForAdminAndProfessors() {
        when(professors.findAll()).thenReturn(List.of(professor("Dr. One", "one@example.com")));

        seeder("admin@example.com", "", "").run();

        List<UserAccount> saved = savedAccounts(2);
        assertNotEquals(saved.get(0).getPasswordHash(), saved.get(1).getPasswordHash());
    }

    @Test
    void onlyTheAdminIsCreatedWhenThereAreNoProfessors() {
        when(professors.findAll()).thenReturn(List.of());

        seeder("admin@example.com", "adminpw", "profpw").run();

        List<UserAccount> saved = savedAccounts(1);
        assertEquals(Role.ADMIN, saved.get(0).getRole());
    }
}