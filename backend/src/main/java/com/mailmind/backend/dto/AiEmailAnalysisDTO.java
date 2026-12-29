package com.mailmind.backend.dto;

import java.util.List;

public record AiEmailAnalysisDTO(
        Long emailId,
        String analysisMode,
        boolean fallbackUsed,
        String fallbackReason,
        String summary,
        String priority,
        String priorityReason,
        List<String> deadlines,
        List<String> actionItems,
        List<String> meetingDetails,
        List<SuggestedTaskDTO> suggestedTasks,
        String suggestedReply,
        String model,
        List<ClassifiedDateDTO> classifiedDates
) {
    public AiEmailAnalysisDTO(
            Long emailId,
            String analysisMode,
            boolean fallbackUsed,
            String fallbackReason,
            String summary,
            String priority,
            String priorityReason,
            List<String> deadlines,
            List<String> actionItems,
            List<String> meetingDetails,
            List<SuggestedTaskDTO> suggestedTasks,
            String suggestedReply,
            String model
    ) {
        this(
                emailId, analysisMode, fallbackUsed, fallbackReason,
                summary, priority, priorityReason, deadlines, actionItems,
                meetingDetails, suggestedTasks, suggestedReply, model, List.of()
        );
    }
}
