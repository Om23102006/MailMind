package com.mailmind.backend.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Encrypts and decrypts sensitive OAuth tokens at rest using AES-256-GCM
 * with a fresh random 12-byte IV per encryption operation.
 */
@Service
public class TokenEncryptionService {

    private static final Logger log = LoggerFactory.getLogger(TokenEncryptionService.class);
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final String FORMAT_PREFIX = "aes256gcm";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecretKeySpec keySpec;
    private final SecureRandom secureRandom = new SecureRandom();

    @Autowired
    public TokenEncryptionService(
            @Value("${mailmind.token-encryption-key:}") String configuredKey
    ) {
        String raw = configuredKey != null ? configuredKey.strip() : "";
        byte[] keyBytes;
        if (raw.isEmpty()) {
            // Never hardcode a static encryption key: generate an ephemeral CSPRNG key in local dev
            keyBytes = new byte[32];
            secureRandom.nextBytes(keyBytes);
            log.warn("MAILMIND_TOKEN_ENCRYPTION_KEY is not set. Using an ephemeral random key for this session. "
                    + "Set a persistent 32+ character key so encrypted Gmail OAuth tokens survive restarts.");
        } else {
            keyBytes = deriveAes256Key(raw);
        }
        this.keySpec = new SecretKeySpec(keyBytes, "AES");
    }

    public String encrypt(String plaintext) {
        if (plaintext == null || plaintext.isEmpty()) {
            return null;
        }
        try {
            byte[] iv = new byte[IV_BYTES];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, new GCMParameterSpec(TAG_BITS, iv));
            byte[] cipherText = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));

            return FORMAT_PREFIX
                    + ":" + Base64.getEncoder().encodeToString(iv)
                    + ":" + Base64.getEncoder().encodeToString(cipherText);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to encrypt OAuth token", ex);
        }
    }

    public String decrypt(String encryptedValue) {
        if (encryptedValue == null || encryptedValue.isBlank()) {
            return null;
        }
        String[] parts = encryptedValue.split(":");
        if (parts.length != 3 || !FORMAT_PREFIX.equals(parts[0])) {
            throw new IllegalStateException("Invalid encrypted token format");
        }
        try {
            byte[] iv = Base64.getDecoder().decode(parts[1]);
            byte[] cipherText = Base64.getDecoder().decode(parts[2]);

            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, keySpec, new GCMParameterSpec(TAG_BITS, iv));
            byte[] plaintext = cipher.doFinal(cipherText);
            return new String(plaintext, StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException ex) {
            throw new IllegalStateException("Failed to decrypt OAuth token. Check MAILMIND_TOKEN_ENCRYPTION_KEY.", ex);
        }
    }

    private byte[] deriveAes256Key(String secret) {
        try {
            MessageDigest sha256 = MessageDigest.getInstance("SHA-256");
            return sha256.digest(secret.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
