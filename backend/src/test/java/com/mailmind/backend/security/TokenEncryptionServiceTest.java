package com.mailmind.backend.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TokenEncryptionServiceTest {

    private final TokenEncryptionService service =
            new TokenEncryptionService("test-encryption-key-with-at-least-32-characters");

    @Test
    void encryptAndDecrypt_roundTripSucceeds() {
        String token = "ya29.sample-oauth-token-value";
        String encrypted = service.encrypt(token);

        assertNotEquals(token, encrypted);
        assertTrue(encrypted.startsWith("aes256gcm:"));
        assertEquals(token, service.decrypt(encrypted));
    }

    @Test
    void encrypt_usesUniqueRandomIvEveryTime() {
        String token = "1//sample-refresh-token";
        assertNotEquals(service.encrypt(token), service.encrypt(token));
    }

    @Test
    void decrypt_tamperedCiphertext_throwsException() {
        String encrypted = service.encrypt("secret-token");
        String tampered = encrypted.substring(0, encrypted.length() - 4) + "AAAA";
        assertThrows(IllegalStateException.class, () -> service.decrypt(tampered));
    }
}
