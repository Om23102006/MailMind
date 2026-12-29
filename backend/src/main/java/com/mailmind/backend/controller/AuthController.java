package com.mailmind.backend.controller;

import com.mailmind.backend.dto.AuthResponseDTO;
import com.mailmind.backend.dto.DeleteAccountRequestDTO;
import com.mailmind.backend.dto.LoginRequestDTO;
import com.mailmind.backend.dto.RegisterRequestDTO;
import com.mailmind.backend.dto.UserResponseDTO;
import com.mailmind.backend.exception.TooManyRequestsException;
import com.mailmind.backend.security.AuthRateLimiter;
import com.mailmind.backend.security.AuthenticatedUser;
import com.mailmind.backend.security.CurrentUserProvider;
import com.mailmind.backend.service.AccountDeletionService;
import com.mailmind.backend.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final AccountDeletionService accountDeletionService;
    private final AuthRateLimiter rateLimiter;
    private final CurrentUserProvider currentUserProvider;

    public AuthController(
            AuthService authService,
            AccountDeletionService accountDeletionService,
            AuthRateLimiter rateLimiter,
            CurrentUserProvider currentUserProvider
    ) {
        this.authService = authService;
        this.accountDeletionService = accountDeletionService;
        this.rateLimiter = rateLimiter;
        this.currentUserProvider = currentUserProvider;
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponseDTO> register(
            @Valid @RequestBody RegisterRequestDTO request,
            HttpServletRequest httpRequest
    ) {
        enforceRateLimit(httpRequest);
        AuthResponseDTO response = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponseDTO> login(
            @Valid @RequestBody LoginRequestDTO request,
            HttpServletRequest httpRequest
    ) {
        enforceRateLimit(httpRequest);
        return ResponseEntity.ok(authService.login(request));
    }

    @GetMapping("/me")
    public ResponseEntity<UserResponseDTO> me(HttpServletRequest httpRequest) {
        AuthenticatedUser current = currentUserProvider.requireCurrentUser(httpRequest);
        return ResponseEntity.ok(authService.getCurrentUser(current.id()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(HttpServletRequest httpRequest) {
        currentUserProvider.requireCurrentUser(httpRequest);
        return ResponseEntity.ok(Map.of("message", "Logged out successfully"));
    }

    @DeleteMapping("/account")
    public ResponseEntity<Map<String, String>> deleteAccount(
            @Valid @RequestBody DeleteAccountRequestDTO request,
            HttpServletRequest httpRequest
    ) {
        enforceRateLimit(httpRequest);
        AuthenticatedUser current = currentUserProvider.requireCurrentUser(httpRequest);
        accountDeletionService.deleteAuthenticatedAccount(current.id(), request);
        return ResponseEntity.ok(Map.of(
                "message", "Your MailMind account and associated active data have been permanently deleted."
        ));
    }

    private void enforceRateLimit(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        String clientIp = (forwarded != null && !forwarded.isBlank())
                ? forwarded.split(",")[0].strip()
                : request.getRemoteAddr();
        if (!rateLimiter.allowRequest(clientIp)) {
            throw new TooManyRequestsException(
                    "Too many authentication attempts. Please wait a minute and try again."
            );
        }
    }
}
