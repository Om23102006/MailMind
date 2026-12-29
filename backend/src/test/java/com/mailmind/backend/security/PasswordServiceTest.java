package com.mailmind.backend.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordServiceTest {

    private final PasswordService passwordService = new PasswordService();

    @Test
    void hashAndVerify_roundTripSucceeds() {
        String raw = "SecurePass123";
        String hash = passwordService.hash(raw);

        assertNotEquals(raw, hash);
        assertTrue(hash.startsWith("pbkdf2_sha256$"));
        assertTrue(passwordService.verify(raw, hash));
        assertFalse(passwordService.verify("WrongPass123", hash));
    }

    @Test
    void hash_usesUniqueSaltEveryTime() {
        String raw = "SecurePass123";
        assertNotEquals(passwordService.hash(raw), passwordService.hash(raw));
    }
}
