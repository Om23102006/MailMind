package com.mailmind.backend.security;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-user sliding-window rate limiter for outbound email sending.
 */
@Component
public class EmailSendRateLimiter {

    private static final int MAX_SENDS_PER_WINDOW = 20;
    private static final long WINDOW_SECONDS = 300; // 20 emails per 5 minutes per user

    private final Map<Long, Deque<Long>> sendsByUser = new ConcurrentHashMap<>();

    public boolean allowSend(Long userId) {
        long now = Instant.now().getEpochSecond();
        long cutoff = now - WINDOW_SECONDS;
        Deque<Long> timestamps = sendsByUser.computeIfAbsent(userId, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && timestamps.peekFirst() < cutoff) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= MAX_SENDS_PER_WINDOW) {
                return false;
            }
            timestamps.addLast(now);
            return true;
        }
    }
}
