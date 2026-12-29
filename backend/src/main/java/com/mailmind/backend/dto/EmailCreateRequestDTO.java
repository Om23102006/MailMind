package com.mailmind.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EmailCreateRequestDTO(
        @NotBlank(message = "Sender name is required")
        @Size(max = 120, message = "Sender name must be at most 120 characters")
        String senderName,

        @NotBlank(message = "Sender email is required")
        @Email(message = "Sender email must be a valid email address")
        @Size(max = 180, message = "Sender email must be at most 180 characters")
        String senderEmail,

        @NotBlank(message = "Recipient email is required")
        @Email(message = "Recipient email must be a valid email address")
        @Size(max = 180, message = "Recipient email must be at most 180 characters")
        String recipientEmail,

        @NotBlank(message = "Subject is required")
        @Size(max = 255, message = "Subject must be at most 255 characters")
        String subject,

        @NotBlank(message = "Email body is required")
        String body,

        @Size(max = 50, message = "Category must be at most 50 characters")
        String category,

        Boolean important,

        @Size(max = 30, message = "Folder must be at most 30 characters")
        String folder
) {
}
