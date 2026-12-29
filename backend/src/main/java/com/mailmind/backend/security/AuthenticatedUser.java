package com.mailmind.backend.security;

public record AuthenticatedUser(
        Long id,
        String email,
        String fullName,
        String role
) {
}
