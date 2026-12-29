package com.mailmind.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Outbound email send payload.
 * Intentionally does NOT accept a sender/from address from the client:
 * the sender is always derived from the authenticated user's connected Gmail account.
 */
public record SendEmailRequestDTO(
        @NotBlank(message = "Recipient (To) email is required")
        @Size(max = 500, message = "Recipient list must be at most 500 characters")
        String to,

        @Size(max = 500, message = "CC list must be at most 500 characters")
        String cc,

        @Size(max = 500, message = "BCC list must be at most 500 characters")
        String bcc,

        @NotBlank(message = "Subject is required")
        @Size(max = 255, message = "Subject must be at most 255 characters")
        String subject,

        @NotBlank(message = "Message body is required")
        String body,

        Boolean html,

        @Size(max = 50, message = "Category must be at most 50 characters")
        String category,

        Long accountId
) {
}
