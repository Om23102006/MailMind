package com.mailmind.backend.service;

import com.mailmind.backend.dto.DashboardStatsDTO;
import com.mailmind.backend.repository.EmailRepository;
import com.mailmind.backend.repository.TaskRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
public class DashboardService {

    private final EmailRepository emailRepository;
    private final TaskRepository taskRepository;

    public DashboardService(EmailRepository emailRepository, TaskRepository taskRepository) {
        this.emailRepository = emailRepository;
        this.taskRepository = taskRepository;
    }

    @Transactional(readOnly = true)
    public DashboardStatsDTO getStats(Long ownerId) {
        long totalEmails = emailRepository.countByOwnerId(ownerId);
        long unreadEmails = emailRepository.countByOwnerIdAndReadFalse(ownerId);
        long importantEmails = emailRepository.countByOwnerIdAndImportantTrue(ownerId);
        long pendingTasks = taskRepository.countByOwnerIdAndCompletedFalse(ownerId);
        long completedTasks = taskRepository.countByOwnerIdAndCompletedTrue(ownerId);
        long totalTasks = pendingTasks + completedTasks;
        long upcomingDeadlines = taskRepository.countUpcomingDeadlines(ownerId, LocalDate.now().plusDays(7));

        return new DashboardStatsDTO(
                totalEmails,
                unreadEmails,
                importantEmails,
                pendingTasks,
                completedTasks,
                totalTasks,
                upcomingDeadlines
        );
    }
}
