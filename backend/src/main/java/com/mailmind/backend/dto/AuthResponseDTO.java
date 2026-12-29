package com.mailmind.backend.dto;

public record AuthResponseDTO(
        String token,
        String tokenType,
        long expiresIn,
        UserResponseDTO user
) {
}
