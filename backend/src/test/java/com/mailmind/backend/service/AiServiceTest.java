package com.mailmind.backend.service;

import com.mailmind.backend.dto.AiEmailAnalysisDTO;
import com.mailmind.backend.dto.AiStatusDTO;
import com.mailmind.backend.entity.Email;
import com.mailmind.backend.entity.User;
import com.mailmind.backend.repository.EmailRepository;
import com.mailmind.backend.repository.TaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AiServiceTest {

    @Mock
    private EmailRepository emailRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private HttpClient httpClient;

    private final LocalEmailIntelligenceService localService = new LocalEmailIntelligenceService();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private Email sampleEmail;

    @BeforeEach
    void setUp() {
        User owner = new User();
        owner.setId(1L);
        owner.setEmail("om@example.com");

        sampleEmail = new Email();
        sampleEmail.setId(1L);
        sampleEmail.setOwner(owner);
        sampleEmail.setSenderName("Rahul Sharma");
        sampleEmail.setSenderEmail("rahul@example.com");
        sampleEmail.setRecipientEmail("om@example.com");
        sampleEmail.setSubject("Urgent: Submit project report");
        sampleEmail.setBody("Hi Om,\nPlease submit the final report tomorrow.\nRegards,\nRahul");
        sampleEmail.setImportant(true);
        sampleEmail.setReceivedAt(LocalDateTime.of(2026, 12, 21, 9, 0));
    }

    @Test
    void getStatus_defaultLocalMode_reportsLocalIntelligenceActive() {
        AiService service = new AiService(
                emailRepository, taskRepository, localService, objectMapper, httpClient,
                "local", "", "gpt-4o-mini", ""
        );
        AiStatusDTO status = service.getStatus();

        assertTrue(status.configured());
        assertEquals("Local Intelligence", status.provider());
    }

    @Test
    void analyzeEmail_localMode_worksWithoutOpenAiKey() {
        when(emailRepository.findById(1L)).thenReturn(Optional.of(sampleEmail));
        when(taskRepository.existsByOwnerIdAndSourceEmailIdAndTitleIgnoreCase(any(), any(), any())).thenReturn(false);

        AiService service = new AiService(
                emailRepository, taskRepository, localService, objectMapper, httpClient,
                "local", "", "gpt-4o-mini", ""
        );

        AiEmailAnalysisDTO result = service.analyzeEmail(1L, 1L);

        assertEquals("LOCAL", result.analysisMode());
        assertFalse(result.fallbackUsed());
        assertEquals("HIGH", result.priority());
        assertFalse(result.actionItems().isEmpty());
        assertFalse(result.suggestedTasks().isEmpty());
    }

    @Test
    void analyzeEmail_openAiModeWithoutKey_fallsBackToLocal() {
        when(emailRepository.findById(1L)).thenReturn(Optional.of(sampleEmail));
        when(taskRepository.existsByOwnerIdAndSourceEmailIdAndTitleIgnoreCase(any(), any(), any())).thenReturn(false);

        AiService service = new AiService(
                emailRepository, taskRepository, localService, objectMapper, httpClient,
                "openai", "", "gpt-4o-mini", ""
        );

        AiEmailAnalysisDTO result = service.analyzeEmail(1L, 1L);

        assertEquals("LOCAL", result.analysisMode());
        assertTrue(result.fallbackUsed());
        assertTrue(result.fallbackReason().contains("OPENAI_API_KEY"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void analyzeEmail_openAiHttp429_fallsBackGracefullyToLocal() throws Exception {
        when(emailRepository.findById(1L)).thenReturn(Optional.of(sampleEmail));
        when(taskRepository.existsByOwnerIdAndSourceEmailIdAndTitleIgnoreCase(any(), any(), any())).thenReturn(false);

        HttpResponse<String> response429 = mock(HttpResponse.class);
        when(response429.statusCode()).thenReturn(429);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(response429);

        AiService service = new AiService(
                emailRepository, taskRepository, localService, objectMapper, httpClient,
                "openai", "sk-test-key", "gpt-4o-mini", "https://api.openai.com/v1/chat/completions"
        );

        AiEmailAnalysisDTO result = service.analyzeEmail(1L, 1L);

        assertEquals("LOCAL", result.analysisMode());
        assertTrue(result.fallbackUsed());
        assertTrue(result.fallbackReason().contains("429"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void analyzeEmail_openAiNetworkError_fallsBackGracefullyToLocal() throws Exception {
        when(emailRepository.findById(1L)).thenReturn(Optional.of(sampleEmail));
        when(taskRepository.existsByOwnerIdAndSourceEmailIdAndTitleIgnoreCase(any(), any(), any())).thenReturn(false);

        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenThrow(new IOException("Connection timed out"));

        AiService service = new AiService(
                emailRepository, taskRepository, localService, objectMapper, httpClient,
                "openai", "sk-test-key", "gpt-4o-mini", "https://api.openai.com/v1/chat/completions"
        );

        AiEmailAnalysisDTO result = service.analyzeEmail(1L, 1L);

        assertEquals("LOCAL", result.analysisMode());
        assertTrue(result.fallbackUsed());
        assertTrue(result.fallbackReason().toLowerCase().contains("network"));
    }
}
