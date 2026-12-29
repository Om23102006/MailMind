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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountDeletionServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private EmailRepository emailRepository;

    @Mock
    private ConnectedEmailAccountRepository connectedAccountRepository;

    @Mock
    private GmailOAuthService gmailOAuthService;

    private PasswordService passwordService;
    private AccountDeletionService deletionService;

    private User userA;
    private ConnectedEmailAccount accountA;

    @BeforeEach
    void setUp() {
        passwordService = new PasswordService();
        deletionService = new AccountDeletionService(
                userRepository,
                taskRepository,
                emailRepository,
                connectedAccountRepository,
                gmailOAuthService,
                passwordService
        );

        userA = new User();
        userA.setId(1L);
        userA.setFullName("Alice");
        userA.setEmail("alice@example.com");
        userA.setPasswordHash(passwordService.hash("CorrectPass1"));

        accountA = new ConnectedEmailAccount();
        accountA.setId(10L);
        accountA.setOwner(userA);
        accountA.setEmailAddress("alice@gmail.com");
        accountA.setEncryptedAccessToken("aes256gcm:fake:access");
        accountA.setEncryptedRefreshToken("aes256gcm:fake:refresh");
        accountA.setStatus("CONNECTED");
    }

    @Test
    void deleteAuthenticatedAccount_revokesTokensAndDeletesAllOwnedDataInFkOrder() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(userA));
        when(connectedAccountRepository.findByOwnerIdOrderByConnectedAtDesc(1L))
                .thenReturn(List.of(accountA));
        doNothing().when(gmailOAuthService).revokeAccountTokensSafely(accountA);

        deletionService.deleteAuthenticatedAccount(1L, new DeleteAccountRequestDTO("CorrectPass1"));

        // Verify strict FK-safe order and owner scoping (User B id=2 is never touched)
        InOrder order = inOrder(gmailOAuthService, taskRepository, emailRepository, connectedAccountRepository, userRepository);
        order.verify(gmailOAuthService).revokeAccountTokensSafely(accountA);
        order.verify(taskRepository).deleteByOwnerId(1L);
        order.verify(emailRepository).deleteByOwnerId(1L);
        order.verify(connectedAccountRepository).deleteByOwnerId(1L);
        order.verify(userRepository).delete(userA);

        verify(taskRepository, never()).deleteByOwnerId(2L);
        verify(emailRepository, never()).deleteByOwnerId(2L);
        verify(connectedAccountRepository, never()).deleteByOwnerId(2L);
    }

    @Test
    void deleteAuthenticatedAccount_incorrectPassword_throwsForbiddenAndDeletesNothing() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(userA));

        assertThrows(ForbiddenException.class, () ->
                deletionService.deleteAuthenticatedAccount(1L, new DeleteAccountRequestDTO("WrongPass1")));

        verify(gmailOAuthService, never()).revokeAccountTokensSafely(any());
        verify(taskRepository, never()).deleteByOwnerId(any());
        verify(emailRepository, never()).deleteByOwnerId(any());
        verify(connectedAccountRepository, never()).deleteByOwnerId(any());
        verify(userRepository, never()).delete(any());
    }

    @Test
    void deleteAuthenticatedAccount_unauthenticatedOrMissingUser_throwsUnauthorized() {
        assertThrows(UnauthorizedException.class, () ->
                deletionService.deleteAuthenticatedAccount(null, new DeleteAccountRequestDTO("CorrectPass1")));

        when(userRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(UnauthorizedException.class, () ->
                deletionService.deleteAuthenticatedAccount(999L, new DeleteAccountRequestDTO("CorrectPass1")));
    }
}
