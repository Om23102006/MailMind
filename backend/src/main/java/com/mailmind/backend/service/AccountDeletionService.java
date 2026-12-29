package com.mailmind.backend.service;

import com.mailmind.backend.dto.DeleteAccountRequestDTO;
import com.mailmind.backend.entity.ConnectedEmailAccount;
import com.mailmind.backend.entity.User;
import com.mailmind.backend.exception.ForbiddenException;
import com.mailmind.backend.exception.UnauthorizedException;
import com.mailmind.backend.repository.ConnectedEmailAccountRepository;
import com.mailmind.backend.repository.EmailRepository;
import com.mailmind.backend.repository.TaskRepository;
import com.mailmind.backend.repository.UserRepository;
import com.mailmind.backend.security.PasswordService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Handles permanent, self-service deletion of the authenticated user's MailMind account
 * and all associated records (tasks, emails, connected Gmail accounts & encrypted tokens).
 */
@Service
public class AccountDeletionService {

    private final UserRepository userRepository;
    private final TaskRepository taskRepository;
    private final EmailRepository emailRepository;
    private final ConnectedEmailAccountRepository connectedAccountRepository;
    private final GmailOAuthService gmailOAuthService;
    private final PasswordService passwordService;

    public AccountDeletionService(
            UserRepository userRepository,
            TaskRepository taskRepository,
            EmailRepository emailRepository,
            ConnectedEmailAccountRepository connectedAccountRepository,
            GmailOAuthService gmailOAuthService,
            PasswordService passwordService
    ) {
        this.userRepository = userRepository;
        this.taskRepository = taskRepository;
        this.emailRepository = emailRepository;
        this.connectedAccountRepository = connectedAccountRepository;
        this.gmailOAuthService = gmailOAuthService;
        this.passwordService = passwordService;
    }

    @Transactional
    public void deleteAuthenticatedAccount(Long authenticatedUserId, DeleteAccountRequestDTO request) {
        if (authenticatedUserId == null) {
            throw new UnauthorizedException("Authentication is required to delete an account");
        }

        User user = userRepository.findById(authenticatedUserId)
                .orElseThrow(() -> new UnauthorizedException("Authenticated user account no longer exists"));

        // Use 403 Forbidden (not 401) for wrong password confirmation so the client does not treat it as an expired JWT
        if (request == null || !passwordService.verify(request.password(), user.getPasswordHash())) {
            throw new ForbiddenException("Incorrect password. Account deletion was cancelled.");
        }

        // 1. Best-effort Google OAuth token revocation & in-memory scrubbing before DB deletion
        List<ConnectedEmailAccount> accounts =
                connectedAccountRepository.findByOwnerIdOrderByConnectedAtDesc(authenticatedUserId);
        for (ConnectedEmailAccount account : accounts) {
            gmailOAuthService.revokeAccountTokensSafely(account);
        }

        // 2. Delete all user-owned data strictly in FK-safe order (never touches other users)
        taskRepository.deleteByOwnerId(authenticatedUserId);
        emailRepository.deleteByOwnerId(authenticatedUserId);
        connectedAccountRepository.deleteByOwnerId(authenticatedUserId);
        userRepository.delete(user);
    }
}
