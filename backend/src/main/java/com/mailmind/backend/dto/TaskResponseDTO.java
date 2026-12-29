package com.mailmind.backend.dto;

import com.mailmind.backend.entity.Email;
import com.mailmind.backend.entity.Task;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record TaskResponseDTO(
        Long id,
        String title,
        String description,
        LocalDate dueDate,
        String priority,
        boolean completed,
        Long emailId,
        String emailSubject,
        String emailSenderName,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public static TaskResponseDTO fromEntity(Task task) {
        Email email = task.getSourceEmail();
        return new TaskResponseDTO(
                task.getId(),
                task.getTitle(),
                task.getDescription(),
                task.getDueDate(),
                task.getPriority(),
                task.isCompleted(),
                email != null ? email.getId() : null,
                email != null ? email.getSubject() : null,
                email != null ? email.getSenderName() : null,
                task.getCreatedAt(),
                task.getUpdatedAt()
        );
    }
}
