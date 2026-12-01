package com.narts.backend.user;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserSeederTest {

    @Mock
    private UserRepository users;

    @Mock
    private PasswordEncoder passwordEncoder;

    private UserSeeder seeder(String password) {
        return new UserSeeder(users, passwordEncoder, "admin@narts.com", password);
    }

    @Test
    void createsAdminWithHashedPasswordFromConfiguration() {
        when(users.count()).thenReturn(0L);
        when(passwordEncoder.encode("a-strong-password")).thenReturn("hashed");

        seeder("a-strong-password").run();

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertThat(saved.getValue().getEmail()).isEqualTo("admin@narts.com");
        assertThat(saved.getValue().getRole()).isEqualTo(Role.ADMIN);
        assertThat(saved.getValue().getPasswordHash()).isEqualTo("hashed");
    }

    @Test
    void createsNoAdminWhenPasswordIsNotSet() {
        when(users.count()).thenReturn(0L);

        seeder("").run();

        verify(users, never()).save(any());
    }

    @Test
    void createsNoAdminWhenPasswordIsTooShort() {
        when(users.count()).thenReturn(0L);

        seeder("short").run();

        verify(users, never()).save(any());
    }

    @Test
    void doesNothingWhenUsersAlreadyExist() {
        when(users.count()).thenReturn(3L);

        seeder("a-strong-password").run();

        verify(users, never()).save(any());
    }
}
