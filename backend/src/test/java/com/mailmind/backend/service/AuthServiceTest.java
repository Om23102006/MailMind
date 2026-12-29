package com.mailmind.backend.service;

import com.mailmind.backend.dto.AuthResponseDTO;
import com.mailmind.backend.dto.LoginRequestDTO;
import com.mailmind.backend.dto.RegisterRequestDTO;
import com.mailmind.backend.entity.User;
import com.mailmind.backend.exception.ConflictException;
import com.mailmind.backend.exception.UnauthorizedException;
import com.mailmind.backend.repository.UserRepository;
import com.mailmind.backend.security.JwtService;
import com.mailmind.backend.security.PasswordService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UserRepository userRepository;

    private PasswordService passwordService;
    private JwtService jwtService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordService = new PasswordService();
        jwtService = new JwtService(
                new ObjectMapper(),
                "unit-test-jwt-secret-key-with-at-least-32-bytes",
                3_600_000L
        );
        authService = new AuthService(userRepository, passwordService, jwtService);
    }

    @Test
    void register_validRequest_hashesPasswordAndReturnsToken() {
        when(userRepository.existsByEmailIgnoreCase("alice@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(1L);
            return u;
        });

        AuthResponseDTO response = authService.register(new RegisterRequestDTO(
                "Alice Smith", "alice@example.com", "StrongPass1", "StrongPass1"
        ));

        assertEquals("Bearer", response.tokenType());
        assertFalse(response.token().isBlank());
        assertEquals("alice@example.com", response.user().email());
    }

    @Test
    void register_duplicateEmail_throwsConflict() {
        when(userRepository.existsByEmailIgnoreCase("alice@example.com")).thenReturn(true);

        assertThrows(ConflictException.class, () -> authService.register(new RegisterRequestDTO(
                "Alice Smith", "alice@example.com", "StrongPass1", "StrongPass1"
        )));
    }

    @Test
    void register_mismatchedPasswords_throwsBadRequest() {
        assertThrows(IllegalArgumentException.class, () -> authService.register(new RegisterRequestDTO(
                "Alice Smith", "alice@example.com", "StrongPass1", "OtherPass1"
        )));
    }

    @Test
    void register_weakPassword_throwsBadRequest() {
        assertThrows(IllegalArgumentException.class, () -> authService.register(new RegisterRequestDTO(
                "Alice Smith", "alice@example.com", "weak", "weak"
        )));
    }

    @Test
    void login_invalidPassword_throwsUnauthorized() {
        User stored = new User();
        stored.setId(1L);
        stored.setEmail("alice@example.com");
        stored.setPasswordHash(passwordService.hash("CorrectPass1"));
        when(userRepository.findByEmailIgnoreCase("alice@example.com")).thenReturn(Optional.of(stored));

        assertThrows(UnauthorizedException.class, () -> authService.login(
                new LoginRequestDTO("alice@example.com", "WrongPass1")
        ));
    }
}
