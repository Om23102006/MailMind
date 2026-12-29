package com.mailmind.backend.controller;

import com.mailmind.backend.dto.AiEmailAnalysisDTO;
import com.mailmind.backend.dto.AiStatusDTO;
import com.mailmind.backend.security.AuthenticatedUser;
import com.mailmind.backend.security.CurrentUserProvider;
import com.mailmind.backend.service.AiService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AiService aiService;
    private final CurrentUserProvider currentUserProvider;

    public AiController(AiService aiService, CurrentUserProvider currentUserProvider) {
        this.aiService = aiService;
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping("/status")
    public ResponseEntity<AiStatusDTO> getStatus(HttpServletRequest httpRequest) {
        currentUserProvider.requireCurrentUser(httpRequest);
        return ResponseEntity.ok(aiService.getStatus());
    }

    @PostMapping("/emails/{id}/analyze")
    public ResponseEntity<AiEmailAnalysisDTO> analyzeEmail(
            @PathVariable Long id,
            HttpServletRequest httpRequest
    ) {
        AuthenticatedUser user = currentUserProvider.requireCurrentUser(httpRequest);
        return ResponseEntity.ok(aiService.analyzeEmail(user.id(), id));
    }
}
