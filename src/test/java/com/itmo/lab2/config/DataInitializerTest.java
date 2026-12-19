package com.itmo.lab2.config;

import com.itmo.lab2.entity.User;
import com.itmo.lab2.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class DataInitializerTest {
    private DataInitializer initializer;
    private UserRepository users;
    private PasswordEncoder encoder;

    @BeforeEach
    void setUp() {
        initializer = new DataInitializer();
        users = mock(UserRepository.class);
        encoder = mock(PasswordEncoder.class);
        ReflectionTestUtils.setField(initializer, "userRepository", users);
        ReflectionTestUtils.setField(initializer, "passwordEncoder", encoder);
        ReflectionTestUtils.setField(initializer, "username", "operator");
        ReflectionTestUtils.setField(initializer, "password", "test-only-long-bootstrap-password");
        ReflectionTestUtils.setField(initializer, "requireStrongPassword", true);
    }

    @Test
    void createsConfiguredAdminOnce() throws Exception {
        when(users.findByUsername("operator")).thenReturn(Optional.empty());
        when(encoder.encode(any())).thenReturn("encoded");
        initializer.run();
        var captor = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(users).save(captor.capture());
        assertThat(captor.getValue().getUsername()).isEqualTo("operator");
        assertThat(captor.getValue().getPassword()).isEqualTo("encoded");
        assertThat(captor.getValue().getRole()).isEqualTo(User.Role.ADMIN);
    }

    @Test
    void preservesExistingPasswordAndRole() throws Exception {
        User existing = new User("operator", "existing-hash", User.Role.USER);
        when(users.findByUsername("operator")).thenReturn(Optional.of(existing));
        initializer.run();
        verify(users, never()).save(any());
        verifyNoInteractions(encoder);
        assertThat(existing.getPassword()).isEqualTo("existing-hash");
        assertThat(existing.getRole()).isEqualTo(User.Role.USER);
    }

    @Test
    void rejectsWeakPasswordWithoutWritingUser() {
        ReflectionTestUtils.setField(initializer, "password", "admin");
        assertThatThrownBy(() -> initializer.run()).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("strong password");
        verifyNoInteractions(users, encoder);
    }

    @Test
    void rejectsBlankUsername() {
        ReflectionTestUtils.setField(initializer, "username", " ");
        assertThatThrownBy(() -> initializer.run()).isInstanceOf(IllegalStateException.class);
        verifyNoInteractions(users, encoder);
    }
}
