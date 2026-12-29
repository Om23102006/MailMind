package com.mailmind.backend.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Self-service account deletion request.
 * Intentionally does NOT accept a user ID — ownership is derived solely from the verified JWT principal.
 */
public record DeleteAccountRequestDTO(
        @NotBlank(message = "Password confirmation is required to delete your account")
        String password
) {
}
