package com.mailmind.backend.dto;

import java.time.LocalDate;

public record SuggestedTaskDTO(
        String title,
        LocalDate dueDate,
        String priority,
        boolean alreadyExists
) {
}
