package com.mailmind.backend.controller;

import com.mailmind.backend.dto.EmailCreateRequestDTO;
import com.mailmind.backend.dto.EmailResponseDTO;
import com.mailmind.backend.dto.SendEmailRequestDTO;
import com.mailmind.backend.security.AuthenticatedUser;
import com.mailmind.backend.security.CurrentUserProvider;
import com.mailmind.backend.service.EmailService;
import com.mailmind.backend.service.GmailSendService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/emails")
public class EmailController {

    private final EmailService emailService;
    private final GmailSendService gmailSendService;
    private final CurrentUserProvider currentUserProvider;

    public EmailController(
            EmailService emailService,
            GmailSendService gmailSendService,
            CurrentUserProvider currentUserProvider
    ) {
        this.emailService = emailService;
        this.gmailSendService = gmailSendService;
        this.currentUserProvider = currentUserProvider;
    }

    @GetMapping
    public ResponseEntity<List<EmailResponseDTO>> getEmails(
            @RequestParam(required = false) String folder,
            @RequestParam(required = false) Boolean important,
            @RequestParam(required = false) Boolean read,
            HttpServletRequest httpRequest
    ) {
        AuthenticatedUser user = currentUserProvider.requireCurrentUser(httpRequest);
        if (Boolean.TRUE.equals(important)) {
            return ResponseEntity.ok(emailService.getImportantEmails(user.id()));
        }
        if (Boolean.FALSE.equals(read)) {
            return ResponseEntity.ok(emailService.getUnreadEmails(user.id()));
        }
        if (folder != null && !folder.isBlank()) {
            return ResponseEntity.ok(emailService.getEmailsByFolder(user.id(), folder));
        }
        return ResponseEntity.ok(emailService.getAllEmails(user.id()));
    }

    @GetMapping("/search")
    public ResponseEntity<List<EmailResponseDTO>> searchEmails(
            @RequestParam(name = "q", defaultValue = "") String query,
            HttpServletRequest httpRequest
    ) {
        AuthenticatedUser user = currentUserProvider.requireCurrentUser(httpRequest);
        return ResponseEntity.ok(emailService.searchEmails(user.id(), query));
    }

    @GetMapping("/important")
    public ResponseEntity<List<EmailResponseDTO>> getImportantEmails(HttpServletRequest httpRequest) {
        AuthenticatedUser user = currentUserProvider.requireCurrentUser(httpRequest);
        return ResponseEntity.ok(emailService.getImportantEmails(user.id()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<EmailResponseDTO> getEmailById(
            @PathVariable Long id,
            HttpServletRequest httpRequest
    ) {
        AuthenticatedUser user = currentUserProvider.requireCurrentUser(httpRequest);
        return ResponseEntity.ok(emailService.getEmailById(user.id(), id));
    }

    @PostMapping
    public ResponseEntity<EmailResponseDTO> createEmail(
            @Valid @RequestBody EmailCreateRequestDTO request,
            HttpServletRequest httpRequest
    ) {
        AuthenticatedUser user = currentUserProvider.requireCurrentUser(httpRequest);
        EmailResponseDTO created = emailService.createEmail(user.id(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PostMapping("/send")
    public ResponseEntity<EmailResponseDTO> sendEmail(
            @Valid @RequestBody SendEmailRequestDTO request,
            HttpServletRequest httpRequest
    ) {
        AuthenticatedUser user = currentUserProvider.requireCurrentUser(httpRequest);
        EmailResponseDTO sent = gmailSendService.sendEmail(user.id(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(sent);
    }

    @PatchMapping("/{id}/important")
    public ResponseEntity<EmailResponseDTO> toggleImportant(
            @PathVariable Long id,
            @RequestParam(required = false) Boolean value,
            HttpServletRequest httpRequest
    ) {
        AuthenticatedUser user = currentUserProvider.requireCurrentUser(httpRequest);
        return ResponseEntity.ok(emailService.toggleImportant(user.id(), id, value));
    }

    @PatchMapping("/{id}/read")
    public ResponseEntity<EmailResponseDTO> markAsRead(
            @PathVariable Long id,
            @RequestParam(defaultValue = "true") boolean value,
            HttpServletRequest httpRequest
    ) {
        AuthenticatedUser user = currentUserProvider.requireCurrentUser(httpRequest);
        return ResponseEntity.ok(emailService.markAsRead(user.id(), id, value));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteEmail(
            @PathVariable Long id,
            HttpServletRequest httpRequest
    ) {
        AuthenticatedUser user = currentUserProvider.requireCurrentUser(httpRequest);
        emailService.deleteEmail(user.id(), id);
        return ResponseEntity.noContent().build();
    }
}
