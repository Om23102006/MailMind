package com.mailmind.backend.service;

import com.mailmind.backend.dto.AiEmailAnalysisDTO;
import com.mailmind.backend.dto.AiStatusDTO;
import com.mailmind.backend.dto.SuggestedTaskDTO;
import com.mailmind.backend.entity.Email;
import com.mailmind.backend.exception.ForbiddenException;
import com.mailmind.backend.exception.ResourceNotFoundException;
import com.mailmind.backend.repository.EmailRepository;
import com.mailmind.backend.repository.TaskRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
public class AiService {

    private final EmailRepository emailRepository;
    private final TaskRepository taskRepository;
    private final LocalEmailIntelligenceService localIntelligenceService;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    private final String provider;
    private final String apiKey;
    private final String model;
    private final String apiUrl;

    @Autowired
    public AiService(
            EmailRepository emailRepository,
            TaskRepository taskRepository,
            LocalEmailIntelligenceService localIntelligenceService,
            ObjectMapper objectMapper,
            @Value("${mailmind.ai.provider:local}") String provider,
            @Value("${openai.api.key:}") String apiKey,
            @Value("${openai.api.model:gpt-4o-mini}") String model,
            @Value("${openai.api.url:https://api.openai.com/v1/chat/completions}") String apiUrl
    ) {
        this(
                emailRepository,
                taskRepository,
                localIntelligenceService,
                objectMapper,
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build(),
                provider,
                apiKey,
                model,
                apiUrl
        );
    }

    AiService(
            EmailRepository emailRepository,
            TaskRepository taskRepository,
            LocalEmailIntelligenceService localIntelligenceService,
            ObjectMapper objectMapper,
            HttpClient httpClient,
            String provider,
            String apiKey,
            String model,
            String apiUrl
    ) {
        this.emailRepository = emailRepository;
        this.taskRepository = taskRepository;
        this.localIntelligenceService = localIntelligenceService;
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
        this.provider = normalizeProvider(provider);
        this.apiKey = apiKey != null ? apiKey.strip() : "";
        this.model = model != null && !model.isBlank() ? model.strip() : "gpt-4o-mini";
        this.apiUrl = apiUrl != null && !apiUrl.isBlank()
                ? apiUrl.strip()
                : "https://api.openai.com/v1/chat/completions";
    }

    public AiStatusDTO getStatus() {
        if ("openai".equals(provider)) {
            if (!apiKey.isEmpty()) {
                return new AiStatusDTO(
                        true,
                        "OpenAI",
                        model,
                        "Optional OpenAI mode is enabled (with automatic fallback to Local Intelligence)."
                );
            }
            return new AiStatusDTO(
                    true,
                    "Local Intelligence",
                    "local-rule-engine-v1",
                    "OpenAI was selected but OPENAI_API_KEY is missing. Falling back to Local Intelligence."
            );
        }

        return new AiStatusDTO(
                true,
                "Local Intelligence",
                "local-rule-engine-v1",
                "Free rule-based Local Email Intelligence is active (no external API or paid credits required)."
        );
    }

    @Transactional(readOnly = true)
    public AiEmailAnalysisDTO analyzeEmail(Long ownerId, Long emailId) {
        Email email = emailRepository.findById(emailId)
                .orElseThrow(() -> new ResourceNotFoundException("Email not found with id: " + emailId));
        if (email.getOwner() == null || !email.getOwner().getId().equals(ownerId)) {
            throw new ForbiddenException("You do not have permission to analyze this email");
        }

        if (!"openai".equals(provider)) {
            return markExistingTasks(ownerId, email.getId(), localIntelligenceService.analyze(email));
        }

        if (apiKey.isEmpty()) {
            return markExistingTasks(
                    ownerId,
                    email.getId(),
                    localIntelligenceService.analyze(
                            email,
                            true,
                            "OPENAI_API_KEY is not configured. Used Local Intelligence instead."
                    )
            );
        }

        try {
            AiEmailAnalysisDTO openAiResult = analyzeWithOpenAi(email);
            return markExistingTasks(ownerId, email.getId(), openAiResult);
        } catch (OpenAiFallbackException ex) {
            return markExistingTasks(
                    ownerId,
                    email.getId(),
                    localIntelligenceService.analyze(email, true, ex.getMessage())
            );
        }
    }

    private AiEmailAnalysisDTO analyzeWithOpenAi(Email email) {
        String systemPrompt = """
                You are MailMind, an email productivity assistant.
                Analyze the email and respond ONLY with a valid JSON object matching this exact schema:
                {
                  "summary": "1-2 concise sentences summarizing the email.",
                  "priority": "HIGH or MEDIUM or LOW",
                  "priorityReason": "Short reason explaining the priority.",
                  "actionItems": ["concrete task 1", "concrete task 2"],
                  "deadlines": ["any detected deadline or due date with context"],
                  "meetingDetails": ["any detected meeting, date, time, or scheduling request"],
                  "suggestedReply": "A polite, concise reply draft."
                }
                Use empty arrays [] if no action items, deadlines, or meetings are present.
                Do not invent deadlines or meetings that are not in the email.
                """;

        String userPrompt = String.format(
                "From: %s <%s>%nTo: %s%nSubject: %s%nReceived: %s%n%nBody:%n%s",
                email.getSenderName(),
                email.getSenderEmail(),
                email.getRecipientEmail(),
                email.getSubject(),
                email.getReceivedAt(),
                email.getBody()
        );

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("model", model);
        payload.put("temperature", 0.2);
        payload.put("response_format", Map.of("type", "json_object"));
        payload.put("messages", List.of(
                Map.of("role", "system", "content", systemPrompt),
                Map.of("role", "user", "content", userPrompt)
        ));

        try {
            String requestBody = objectMapper.writeValueAsString(payload);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(apiUrl))
                    .timeout(Duration.ofSeconds(30))
                    .header("Content-Type", "application/json")
                    .header("Authorization", "Bearer " + apiKey)
                    .POST(HttpRequest.BodyPublishers.ofString(requestBody))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 429) {
                throw new OpenAiFallbackException(
                        "OpenAI rate limit or quota exceeded (HTTP 429). Fell back to Local Intelligence."
                );
            }
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new OpenAiFallbackException(
                        "OpenAI API returned HTTP " + response.statusCode() + ". Fell back to Local Intelligence."
                );
            }

            JsonNode root = objectMapper.readTree(response.body());
            String content = root.path("choices").path(0).path("message").path("content").asString("");
            if (content.isBlank()) {
                throw new OpenAiFallbackException(
                        "OpenAI returned an empty response. Fell back to Local Intelligence."
                );
            }

            JsonNode parsed = objectMapper.readTree(content);
            List<String> actionItems = readStringList(parsed.path("actionItems"));
            List<String> deadlines = readStringList(parsed.path("deadlines"));
            List<String> meetings = readStringList(parsed.path("meetingDetails"));
            if (meetings.isEmpty()) {
                meetings = readStringList(parsed.path("meetings"));
            }

            String priority = normalizePriority(parsed.path("priority").asString("MEDIUM"));
            String priorityReason = parsed.path("priorityReason").asString("");
            if (priorityReason.isBlank()) {
                priorityReason = "Assessed by OpenAI based on email content.";
            }

            List<SuggestedTaskDTO> suggestedTasks = actionItems.stream()
                    .map(item -> new SuggestedTaskDTO(
                            item.length() > 180 ? item.substring(0, 177).strip() + "..." : item,
                            null,
                            priority,
                            false
                    ))
                    .toList();

            return new AiEmailAnalysisDTO(
                    email.getId(),
                    "OPENAI",
                    false,
                    null,
                    parsed.path("summary").asString(""),
                    priority,
                    priorityReason,
                    deadlines,
                    actionItems,
                    meetings,
                    suggestedTasks,
                    parsed.path("suggestedReply").asString(""),
                    model
            );
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new OpenAiFallbackException("OpenAI request was interrupted. Fell back to Local Intelligence.");
        } catch (IOException e) {
            throw new OpenAiFallbackException(
                    "Could not reach OpenAI API (network error). Fell back to Local Intelligence."
            );
        } catch (RuntimeException e) {
            if (e instanceof OpenAiFallbackException) {
                throw e;
            }
            throw new OpenAiFallbackException(
                    "OpenAI response could not be parsed. Fell back to Local Intelligence."
            );
        }
    }

    private AiEmailAnalysisDTO markExistingTasks(Long ownerId, Long emailId, AiEmailAnalysisDTO dto) {
        if (dto.suggestedTasks() == null || dto.suggestedTasks().isEmpty()) {
            return dto;
        }
        List<SuggestedTaskDTO> annotated = dto.suggestedTasks().stream()
                .map(task -> new SuggestedTaskDTO(
                        task.title(),
                        task.dueDate(),
                        task.priority(),
                        taskRepository.existsByOwnerIdAndSourceEmailIdAndTitleIgnoreCase(ownerId, emailId, task.title())
                ))
                .toList();

        return new AiEmailAnalysisDTO(
                dto.emailId(),
                dto.analysisMode(),
                dto.fallbackUsed(),
                dto.fallbackReason(),
                dto.summary(),
                dto.priority(),
                dto.priorityReason(),
                dto.deadlines(),
                dto.actionItems(),
                dto.meetingDetails(),
                annotated,
                dto.suggestedReply(),
                dto.model(),
                dto.classifiedDates()
        );
    }

    private List<String> readStringList(JsonNode node) {
        List<String> result = new ArrayList<>();
        if (node != null && node.isArray()) {
            for (JsonNode item : node) {
                String value = item.asString("").strip();
                if (!value.isEmpty()) {
                    result.add(value);
                }
            }
        }
        return result;
    }

    private String normalizeProvider(String rawProvider) {
        if (rawProvider == null || rawProvider.isBlank()) {
            return "local";
        }
        return rawProvider.strip().toLowerCase(Locale.ENGLISH);
    }

    private String normalizePriority(String raw) {
        String upper = raw != null ? raw.strip().toUpperCase(Locale.ENGLISH) : "MEDIUM";
        return switch (upper) {
            case "HIGH", "MEDIUM", "LOW" -> upper;
            default -> "MEDIUM";
        };
    }

    private static class OpenAiFallbackException extends RuntimeException {
        OpenAiFallbackException(String message) {
            super(message);
        }
    }
}
