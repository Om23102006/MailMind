package com.mailmind.backend.dto;

public record DashboardStatsDTO(
        long totalEmails,
        long unreadEmails,
        long importantEmails,
        long pendingTasks,
        long completedTasks,
        long totalTasks,
        long upcomingDeadlines
) {
}
