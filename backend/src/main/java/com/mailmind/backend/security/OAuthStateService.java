package com.mailmind.backend.security;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Generates and validates single-use, time-limited CSRF state tokens
 * bound to the authenticated MailMind user who initiated Google OAuth 2.0.
 */
@Component
public class OAuthStateService {

    private static final long STATE_TTL_SECONDS = 600; // 10 minutes
    private final SecureRandom secureRandom = new SecureRandom();
    private final Map<String, StateEntry> states = new ConcurrentHashMap<>();

    private record StateEntry(Long userId, long expiresAtEpochSeconds) {
    }

    public String createState(Long userId) {
        cleanupExpired();
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        states.put(state, new StateEntry(userId, Instant.now().getEpochSecond() + STATE_TTL_SECONDS));
        return state;
    }

    /**
     * Atomically consumes and validates a state token. Returns the owning userId if valid.
     */
    public Optional<Long> consumeAndValidate(String state) {
        if (state == null || state.isBlank()) {
            return Optional.empty();
        }
        StateEntry entry = states.remove(state.strip());
        if (entry == null) {
            return Optional.empty();
        }
        if (entry.expiresAtEpochSeconds() < Instant.now().getEpochSecond()) {
            return Optional.empty();
        }
        return Optional.of(entry.userId());
    }

    private void cleanupExpired() {
        long now = Instant.now().getEpochSecond();
        states.entrySet().removeIf(e -> e.getValue().expiresAtEpochSeconds() < now);
    }
}
