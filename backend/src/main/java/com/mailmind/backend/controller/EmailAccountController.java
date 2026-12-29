package com.mailmind.backend.controller;

import com.mailmind.backend.dto.ConnectedEmailAccountResponseDTO;
import com.mailmind.backend.dto.GoogleOAuthUrlResponseDTO;
import com.mailmind.backend.security.AuthenticatedUser;
import com.mailmind.backend.security.CurrentUserProvider;
import com.mailmind.backend.service.GmailOAuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/email-accounts")
public class EmailAccountController {

    private final GmailOAuthService oauthService;
    private final CurrentUserProvider currentUserProvider;

    public EmailAccountController(
            GmailOAuthService oauthService,
            CurrentUserProvider currentUserProvider
    ) {
        this.oauthService = oauthService;
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping
    public ResponseEntity<List<ConnectedEmailAccountResponseDTO>> listAccounts(HttpServletRequest request) {
        AuthenticatedUser user = currentUserProvider.requireCurrentUser(request);
        return ResponseEntity.ok(oauthService.listAccounts(user.id()));
    }

    @GetMapping("/google/authorize-url")
    public ResponseEntity<GoogleOAuthUrlResponseDTO> getGoogleAuthorizeUrl(HttpServletRequest request) {
        AuthenticatedUser user = currentUserProvider.requireCurrentUser(request);
        return ResponseEntity.ok(oauthService.buildAuthorizationUrl(user.id()));
    }

    /**
     * Google OAuth 2.0 callback endpoint.
     * Ownership and CSRF protection are enforced via the single-use `state` token
     * bound to the authenticated MailMind user who initiated the flow.
     */
    @GetMapping("/google/callback")
    public void handleGoogleCallback(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String error,
            HttpServletResponse response
    ) throws IOException {
        String frontendBase = oauthService.getFrontendRedirectBase();
        try {
            ConnectedEmailAccountResponseDTO account = oauthService.handleCallback(code, state, error);
            String emailParam = URLEncoder.encode(account.emailAddress(), StandardCharsets.UTF_8);
            response.sendRedirect(frontendBase + "/?oauth=success&provider=gmail&email=" + emailParam);
        } catch (RuntimeException ex) {
            String msgParam = URLEncoder.encode(
                    ex.getMessage() != null ? ex.getMessage() : "Could not connect Gmail account.",
                    StandardCharsets.UTF_8
            );
            response.sendRedirect(frontendBase + "/?oauth=error&message=" + msgParam);
        }
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Map<String, String>> disconnectAccount(
            @PathVariable Long id,
            HttpServletRequest request
    ) {
        AuthenticatedUser user = currentUserProvider.requireCurrentUser(request);
        oauthService.disconnectAccount(user.id(), id);
        return ResponseEntity.ok(Map.of("message", "Gmail account disconnected successfully."));
    }
}
