package com.mailmind.backend.security;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simple thread-safe in-memory per-IP sliding window rate limiter for auth endpoints.
 */
@Component
public class AuthRateLimiter {

    private static final int MAX_ATTEMPTS = 20;
    private static final long WINDOW_SECONDS = 60;

    private final Map<String, Deque<Long>> attemptsByIp = new ConcurrentHashMap<>();

    public boolean allowRequest(String clientIp) {
        String key = (clientIp == null || clientIp.isBlank()) ? "unknown" : clientIp.strip();
        long now = Instant.now().getEpochSecond();
        long cutoff = now - WINDOW_SECONDS;

        Deque<Long> timestamps = attemptsByIp.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst() < cutoff) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= MAX_ATTEMPTS) {
                return false;
            }
            timestamps.addLast(now);
            return true;
        }
    }
}
