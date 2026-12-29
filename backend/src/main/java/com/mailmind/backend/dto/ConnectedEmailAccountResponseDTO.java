package com.mailmind.backend.dto;

import com.mailmind.backend.entity.ConnectedEmailAccount;

import java.time.LocalDateTime;

/**
 * Safe metadata representation of a connected email account.
 * NEVER exposes access tokens, refresh tokens, or client secrets.
 */
public record ConnectedEmailAccountResponseDTO(
        Long id,
        String provider,
        String emailAddress,
        String status,
        String scope,
        LocalDateTime tokenExpiresAt,
        LocalDateTime connectedAt,
        LocalDateTime updatedAt
) {
    public static ConnectedEmailAccountResponseDTO fromEntity(ConnectedEmailAccount account) {
        return new ConnectedEmailAccountResponseDTO(
                account.getId(),
                account.getProvider(),
                account.getEmailAddress(),
                account.getStatus(),
                account.getScope(),
                account.getTokenExpiresAt(),
                account.getConnectedAt(),
                account.getUpdatedAt()
        );
    }
}
