package com.mailmind.backend.dto;

import com.mailmind.backend.entity.Email;

import java.time.LocalDateTime;

public record EmailResponseDTO(
        Long id,
        String senderName,
        String senderEmail,
        String recipientEmail,
        String ccEmails,
        String bccEmails,
        String subject,
        String preview,
        String body,
        boolean html,
        String category,
        boolean important,
        boolean read,
        String folder,
        String sentViaProvider,
        String externalMessageId,
        Long connectedAccountId,
        LocalDateTime receivedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public static EmailResponseDTO fromEntity(Email email) {
        return new EmailResponseDTO(
                email.getId(),
                email.getSenderName(),
                email.getSenderEmail(),
                email.getRecipientEmail(),
                email.getCcEmails(),
                email.getBccEmails(),
                email.getSubject(),
                email.getPreview(),
                email.getBody(),
                email.isHtml(),
                email.getCategory(),
                email.isImportant(),
                email.isRead(),
                email.getFolder(),
                email.getSentViaProvider(),
                email.getExternalMessageId(),
                email.getConnectedAccount() != null ? email.getConnectedAccount().getId() : null,
                email.getReceivedAt(),
                email.getCreatedAt(),
                email.getUpdatedAt()
        );
    }
}
