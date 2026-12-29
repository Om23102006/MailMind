package com.mailmind.backend.security;

import com.mailmind.backend.entity.User;
import com.mailmind.backend.exception.UnauthorizedException;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final String secret = "test-secret-key-that-is-at-least-32-characters-long";

    private User sampleUser() {
        User u = new User();
        u.setId(42L);
        u.setFullName("Alice Demo");
        u.setEmail("alice@example.com");
        u.setRole("USER");
        return u;
    }

    @Test
    void generateAndParse_returnsAuthenticatedUser() {
        JwtService jwtService = new JwtService(objectMapper, secret, 60_000L);
        String token = jwtService.generateToken(sampleUser());

        AuthenticatedUser parsed = jwtService.parseAndValidate(token);
        assertEquals(42L, parsed.id());
        assertEquals("alice@example.com", parsed.email());
        assertEquals("Alice Demo", parsed.fullName());
        assertEquals("USER", parsed.role());
    }

    @Test
    void parse_tamperedSignature_throwsUnauthorized() {
        JwtService jwtService = new JwtService(objectMapper, secret, 60_000L);
        String token = jwtService.generateToken(sampleUser());
        String tampered = token.substring(0, token.length() - 4) + "AAAA";

        assertThrows(UnauthorizedException.class, () -> jwtService.parseAndValidate(tampered));
    }

    @Test
    void parse_wrongSecret_throwsUnauthorized() {
        JwtService issuer = new JwtService(objectMapper, secret, 60_000L);
        JwtService verifier = new JwtService(objectMapper, "another-different-secret-key-32-chars-minimum", 60_000L);

        String token = issuer.generateToken(sampleUser());
        assertThrows(UnauthorizedException.class, () -> verifier.parseAndValidate(token));
    }
}
