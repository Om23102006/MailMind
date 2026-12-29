package com.mailmind.backend.dto;

public record AiStatusDTO(
        boolean configured,
        String provider,
        String model,
        String message
) {
}
