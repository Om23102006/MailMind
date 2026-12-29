package com.mailmind.backend.service;

import com.mailmind.backend.dto.EmailResponseDTO;
import com.mailmind.backend.dto.SendEmailRequestDTO;
import com.mailmind.backend.entity.ConnectedEmailAccount;
import com.mailmind.backend.entity.Email;
import com.mailmind.backend.entity.User;
import com.mailmind.backend.exception.EmailSendException;
import com.mailmind.backend.exception.ForbiddenException;
import com.mailmind.backend.repository.ConnectedEmailAccountRepository;
import com.mailmind.backend.repository.EmailRepository;
import com.mailmind.backend.repository.UserRepository;
import com.mailmind.backend.security.EmailSendRateLimiter;
import com.mailmind.backend.security.OAuthStateService;
import com.mailmind.backend.security.TokenEncryptionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GmailMultiUserSendingTest {

    @Mock
    private ConnectedEmailAccountRepository accountRepository;

    @Mock
    private EmailRepository emailRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private HttpClient httpClient;

    private TokenEncryptionService encryptionService;
    private GmailOAuthService oauthService;
    private GmailSendService sendService;
    private ObjectMapper objectMapper;

    private User userA;
    private User userB;
    private ConnectedEmailAccount accountA;
    private ConnectedEmailAccount accountB;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        encryptionService = new TokenEncryptionService("test-encryption-key-with-at-least-32-characters");
        oauthService = new GmailOAuthService(
                accountRepository,
                userRepository,
                encryptionService,
                new OAuthStateService(),
                objectMapper,
                httpClient,
                "test-client-id",
                "test-client-secret",
                "http://localhost:8080/api/email-accounts/google/callback",
                "http://localhost:5173"
        );
        sendService = new GmailSendService(
                accountRepository,
                emailRepository,
                userRepository,
                oauthService,
                new EmailSendRateLimiter(),
                objectMapper,
                httpClient
        );

        userA = new User();
        userA.setId(1L);
        userA.setFullName("Alice");
        userA.setEmail("alice@mailmind.app");

        userB = new User();
        userB.setId(2L);
        userB.setFullName("Bob");
        userB.setEmail("bob@mailmind.app");

        accountA = new ConnectedEmailAccount();
        accountA.setId(10L);
        accountA.setOwner(userA);
        accountA.setEmailAddress("alice.sender@gmail.com");
        accountA.setEncryptedAccessToken(encryptionService.encrypt("alice-access-token"));
        accountA.setEncryptedRefreshToken(encryptionService.encrypt("alice-refresh-token"));
        accountA.setTokenExpiresAt(LocalDateTime.now().plusMinutes(30));
        accountA.setStatus("CONNECTED");

        accountB = new ConnectedEmailAccount();
        accountB.setId(20L);
        accountB.setOwner(userB);
        accountB.setEmailAddress("bob.sender@gmail.com");
        accountB.setEncryptedAccessToken(encryptionService.encrypt("bob-access-token"));
        accountB.setEncryptedRefreshToken(encryptionService.encrypt("bob-refresh-token"));
        accountB.setTokenExpiresAt(LocalDateTime.now().plusMinutes(30));
        accountB.setStatus("CONNECTED");
    }

    @Test
    @SuppressWarnings("unchecked")
    void twoUsers_sendFromTheirOwnConnectedGmailAccounts() throws Exception {
        when(userRepository.findById(1L)).thenReturn(Optional.of(userA));
        when(userRepository.findById(2L)).thenReturn(Optional.of(userB));
        when(accountRepository.findById(10L)).thenReturn(Optional.of(accountA));
        when(accountRepository.findById(20L)).thenReturn(Optional.of(accountB));
        when(emailRepository.save(any(Email.class))).thenAnswer(inv -> {
            Email e = inv.getArgument(0);
            e.setId(99L);
            return e;
        });

        HttpResponse<String> okResp = mock(HttpResponse.class);
        when(okResp.statusCode()).thenReturn(200);
        when(okResp.body()).thenReturn("{\"id\":\"gmail-msg-123\"}");
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenReturn(okResp);

        EmailResponseDTO sentA = sendService.sendEmail(1L, new SendEmailRequestDTO(
                "client@example.com", "cc@example.com", "bcc@example.com",
                "Hello from Alice", "<p>Hi</p>", true, "Sent", 10L
        ));
        assertEquals("alice.sender@gmail.com", sentA.senderEmail());
        assertEquals("SENT", sentA.folder());
        assertEquals("GMAIL", sentA.sentViaProvider());
        assertEquals("gmail-msg-123", sentA.externalMessageId());
        assertTrue(sentA.html());

        EmailResponseDTO sentB = sendService.sendEmail(2L, new SendEmailRequestDTO(
                "other@example.com", null, null,
                "Hello from Bob", "Plain text body", false, "Sent", 20L
        ));
        assertEquals("bob.sender@gmail.com", sentB.senderEmail());
        assertEquals("SENT", sentB.folder());
    }

    @Test
    void userA_cannotAccessOrSendFromUserBConnectedAccount() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(userA));
        when(accountRepository.findById(20L)).thenReturn(Optional.of(accountB));

        assertThrows(ForbiddenException.class, () -> oauthService.disconnectAccount(1L, 20L));
        assertThrows(ForbiddenException.class, () -> sendService.sendEmail(1L, new SendEmailRequestDTO(
                "x@example.com", null, null, "Spoof attempt", "Body", false, "Sent", 20L
        )));
    }

    @Test
    void sendEmail_whenNoConnectedAccount_throwsBadRequestAndNeverFallsBack() {
        when(userRepository.findById(1L)).thenReturn(Optional.of(userA));
        when(accountRepository.findFirstByOwnerIdAndStatusOrderByUpdatedAtDesc(1L, "CONNECTED"))
                .thenReturn(Optional.empty());

        assertThrows(EmailSendException.class, () -> sendService.sendEmail(1L, new SendEmailRequestDTO(
                "x@example.com", null, null, "No account", "Body", false, "Sent", null
        )));
        verify(emailRepository, never()).save(any(Email.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void sendEmail_whenAccessTokenExpired_refreshesAndSends() throws Exception {
        accountA.setTokenExpiresAt(LocalDateTime.now().minusMinutes(5));
        when(userRepository.findById(1L)).thenReturn(Optional.of(userA));
        when(accountRepository.findById(10L)).thenReturn(Optional.of(accountA));
        when(emailRepository.save(any(Email.class))).thenAnswer(inv -> inv.getArgument(0));

        HttpResponse<String> refreshResp = mock(HttpResponse.class);
        when(refreshResp.statusCode()).thenReturn(200);
        when(refreshResp.body()).thenReturn("{\"access_token\":\"new-access-token\",\"expires_in\":3600}");

        HttpResponse<String> sendResp = mock(HttpResponse.class);
        when(sendResp.statusCode()).thenReturn(200);
        when(sendResp.body()).thenReturn("{\"id\":\"gmail-msg-refreshed\"}");

        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(refreshResp)
                .thenReturn(sendResp);

        EmailResponseDTO result = sendService.sendEmail(1L, new SendEmailRequestDTO(
                "dest@example.com", null, null, "Refreshed", "Body", false, "Sent", 10L
        ));
        assertEquals("gmail-msg-refreshed", result.externalMessageId());
    }

    @Test
    @SuppressWarnings("unchecked")
    void sendEmail_whenOAuthRevoked_marksReauthRequired() throws Exception {
        accountA.setTokenExpiresAt(LocalDateTime.now().minusMinutes(5));
        when(userRepository.findById(1L)).thenReturn(Optional.of(userA));
        when(accountRepository.findById(10L)).thenReturn(Optional.of(accountA));

        HttpResponse<String> revokedResp = mock(HttpResponse.class);
        when(revokedResp.statusCode()).thenReturn(400);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(revokedResp);

        EmailSendException ex = assertThrows(EmailSendException.class, () -> sendService.sendEmail(1L, new SendEmailRequestDTO(
                "dest@example.com", null, null, "Revoked", "Body", false, "Sent", 10L
        )));
        assertEquals(org.springframework.http.HttpStatus.FAILED_DEPENDENCY, ex.getStatus());
        assertEquals("REAUTH_REQUIRED", accountA.getStatus());
        verify(emailRepository, never()).save(any(Email.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void sendEmail_whenGmailApiFails_doesNotSaveFakeSentRecord() throws Exception {
        when(userRepository.findById(1L)).thenReturn(Optional.of(userA));
        when(accountRepository.findById(10L)).thenReturn(Optional.of(accountA));

        HttpResponse<String> failResp = mock(HttpResponse.class);
        when(failResp.statusCode()).thenReturn(500);
        when(httpClient.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(failResp);

        assertThrows(EmailSendException.class, () -> sendService.sendEmail(1L, new SendEmailRequestDTO(
                "dest@example.com", null, null, "Fail test", "Body", false, "Sent", 10L
        )));
        verify(emailRepository, never()).save(any(Email.class));
    }
}
