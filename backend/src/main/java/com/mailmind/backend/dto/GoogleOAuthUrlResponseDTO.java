package com.mailmind.backend.dto;

public record GoogleOAuthUrlResponseDTO(
        boolean configured,
        String authorizationUrl,
        String message
) {
}
