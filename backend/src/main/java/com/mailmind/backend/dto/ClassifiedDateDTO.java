package com.mailmind.backend.dto;

import java.time.LocalDate;

public record ClassifiedDateDTO(
        String type,
        String label,
        LocalDate date,
        String context
) {
}
