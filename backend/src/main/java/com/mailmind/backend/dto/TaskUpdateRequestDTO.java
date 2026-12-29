package com.mailmind.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record TaskUpdateRequestDTO(
        @NotBlank(message = "Task title is required")
        @Size(max = 200, message = "Task title must be at most 200 characters")
        String title,

        String description,

        LocalDate dueDate,

        @Size(max = 20, message = "Priority must be at most 20 characters")
        String priority,

        Boolean completed
) {
}
