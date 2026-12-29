package com.mailmind.backend.service;

import com.mailmind.backend.dto.EmailResponseDTO;
import com.mailmind.backend.dto.SendEmailRequestDTO;
import com.mailmind.backend.entity.ConnectedEmailAccount;
import com.mailmind.backend.entity.Email;
import com.mailmind.backend.entity.User;
import com.mailmind.backend.exception.EmailSendException;
import com.mailmind.backend.exception.TooManyRequestsException;
import com.mailmind.backend.exception.UnauthorizedException;
import com.mailmind.backend.repository.ConnectedEmailAccountRepository;
import com.mailmind.backend.repository.EmailRepository;
import com.mailmind.backend.repository.UserRepository;
import com.mailmind.backend.security.EmailSendRateLimiter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Map;

/**
 * Sends emails exclusively through the authenticated MailMind user's own
 * connected Gmail OAuth 2.0 account via the official Gmail API (users/me/messages/send).
 * Never falls back to a shared account or another user's credentials.
 */
@Service
public class GmailSendService {

    private static final Logger log = LoggerFactory.getLogger(GmailSendService.class);
    private static final String GMAIL_SEND_ENDPOINT = "https://gmail.googleapis.com/gmail/v1/users/me/messages/send";

    private final ConnectedEmailAccountRepository accountRepository;
    private final EmailRepository emailRepository;
    private final UserRepository userRepository;
    private final GmailOAuthService oauthService;
    private final EmailSendRateLimiter sendRateLimiter;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Autowired
    public GmailSendService(
            ConnectedEmailAccountRepository accountRepository,
            EmailRepository emailRepository,
            UserRepository userRepository,
            GmailOAuthService oauthService,
            EmailSendRateLimiter sendRateLimiter,
            ObjectMapper objectMapper
    ) {
        this(
                accountRepository,
                emailRepository,
                userRepository,
                oauthService,
                sendRateLimiter,
                objectMapper,
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()
        );
    }

    GmailSendService(
            ConnectedEmailAccountRepository accountRepository,
            EmailRepository emailRepository,
            UserRepository userRepository,
            GmailOAuthService oauthService,
            EmailSendRateLimiter sendRateLimiter,
            ObjectMapper objectMapper,
            HttpClient httpClient
    ) {
        this.accountRepository = accountRepository;
        this.emailRepository = emailRepository;
        this.userRepository = userRepository;
        this.oauthService = oauthService;
        this.sendRateLimiter = sendRateLimiter;
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
    }

    @Transactional(noRollbackFor = EmailSendException.class)
    public EmailResponseDTO sendEmail(Long ownerId, SendEmailRequestDTO request) {
        if (!sendRateLimiter.allowSend(ownerId)) {
            throw new TooManyRequestsException(
                    "Email sending rate limit reached. Please wait a few minutes before sending more emails."
            );
        }

        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new UnauthorizedException("Authenticated user not found"));

        // Strictly resolve an account owned by THIS authenticated user — never fall back to another user
        ConnectedEmailAccount account;
        if (request.accountId() != null) {
            account = oauthService.findOwnedAccountOrThrow(ownerId, request.accountId());
        } else {
            account = accountRepository
                    .findFirstByOwnerIdAndStatusOrderByUpdatedAtDesc(ownerId, "CONNECTED")
                    .orElseThrow(() -> new EmailSendException(
                            HttpStatus.BAD_REQUEST,
                            "No connected Gmail account found. Connect your Gmail account in Settings → Connected Email Accounts."
                    ));
        }

        if (!"CONNECTED".equals(account.getStatus())) {
            throw new EmailSendException(
                    HttpStatus.FAILED_DEPENDENCY,
                    "Your Gmail account requires reconnection before sending emails."
            );
        }

        boolean isHtml = Boolean.TRUE.equals(request.html());
        String rawMime = buildRawMimeMessage(
                account.getEmailAddress(),
                sanitizeHeader(request.to()),
                sanitizeHeader(request.cc()),
                sanitizeHeader(request.bcc()),
                sanitizeHeader(request.subject()),
                request.body(),
                isHtml
        );
        String encodedRaw = Base64.getUrlEncoder().withoutPadding()
                .encodeToString(rawMime.getBytes(StandardCharsets.UTF_8));

        String accessToken = oauthService.getValidAccessToken(account);
        HttpResponse<String> response = callGmailSendApi(accessToken, encodedRaw);

        // Retry once with refreshed token if Gmail returned 401
        if (response.statusCode() == 401) {
            String refreshedToken = oauthService.refreshAccessToken(account);
            response = callGmailSendApi(refreshedToken, encodedRaw);
        }

        if (response.statusCode() == 401 || response.statusCode() == 403) {
            String googleMessage = extractGoogleErrorMessage(response.body());
            log.warn("Gmail API send failed with HTTP {} for accountId={}: {}",
                    response.statusCode(), account.getId(), googleMessage);

            String lowerMsg = googleMessage.toLowerCase();
            if (response.statusCode() == 403
                    && (lowerMsg.contains("has not been used")
                    || lowerMsg.contains("is disabled")
                    || lowerMsg.contains("accessnotconfigured"))) {
                throw new EmailSendException(
                        HttpStatus.FAILED_DEPENDENCY,
                        "Gmail API is not enabled in your Google Cloud project. Enable 'Gmail API' in Google Cloud Console → APIs & Services → Library, wait 1–2 minutes, and try again."
                );
            }
            if (response.statusCode() == 403
                    && (lowerMsg.contains("insufficient")
                    || lowerMsg.contains("scope"))) {
                oauthService.markReauthRequired(account);
                throw new EmailSendException(
                        HttpStatus.FAILED_DEPENDENCY,
                        "Missing Gmail send permission. Disconnect and reconnect Gmail in Settings, and make sure to approve the permission to send email."
                );
            }

            oauthService.markReauthRequired(account);
            throw new EmailSendException(
                    HttpStatus.FAILED_DEPENDENCY,
                    "Gmail authorization expired or was revoked. Please reconnect Gmail in Settings."
            );
        }

        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw new EmailSendException(
                    HttpStatus.BAD_GATEWAY,
                    "Gmail API failed to send email (HTTP " + response.statusCode() + ")."
            );
        }

        String externalId = null;
        try {
            JsonNode json = objectMapper.readTree(response.body());
            externalId = json.path("id").asString(null);
        } catch (RuntimeException ignored) {
            // Send succeeded even if ID parsing fails
        }

        // Persist the successfully sent email in the authenticated user's Sent records
        Email sent = new Email();
        sent.setOwner(owner);
        sent.setConnectedAccount(account);
        sent.setSenderName(owner.getFullName());
        sent.setSenderEmail(account.getEmailAddress());
        sent.setRecipientEmail(sanitizeHeader(request.to()));
        sent.setCcEmails(nullIfBlank(sanitizeHeader(request.cc())));
        sent.setBccEmails(nullIfBlank(sanitizeHeader(request.bcc())));
        sent.setSubject(sanitizeHeader(request.subject()));
        sent.setBody(request.body());
        sent.setHtml(isHtml);
        sent.setCategory(
                request.category() != null && !request.category().isBlank()
                        ? request.category().strip()
                        : "Sent"
        );
        sent.setImportant(false);
        sent.setRead(true);
        sent.setFolder("SENT");
        sent.setSentViaProvider("GMAIL");
        sent.setExternalMessageId(externalId);
        sent.setReceivedAt(LocalDateTime.now());

        return EmailResponseDTO.fromEntity(emailRepository.save(sent));
    }

    private HttpResponse<String> callGmailSendApi(String accessToken, String encodedRaw) {
        try {
            String payload = objectMapper.writeValueAsString(Map.of("raw", encodedRaw));
            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(GMAIL_SEND_ENDPOINT))
                    .timeout(Duration.ofSeconds(20))
                    .header("Authorization", "Bearer " + accessToken)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(payload))
                    .build();
            return httpClient.send(httpRequest, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new EmailSendException(HttpStatus.BAD_GATEWAY, "Gmail send request was interrupted.");
        } catch (IOException ex) {
            throw new EmailSendException(HttpStatus.BAD_GATEWAY, "Network error while sending email via Gmail API.");
        }
    }

    String buildRawMimeMessage(
            String fromAddress,
            String to,
            String cc,
            String bcc,
            String subject,
            String body,
            boolean html
    ) {
        StringBuilder mime = new StringBuilder();
        mime.append("From: ").append(sanitizeHeader(fromAddress)).append("\r\n");
        mime.append("To: ").append(to).append("\r\n");
        if (cc != null && !cc.isBlank()) {
            mime.append("Cc: ").append(cc).append("\r\n");
        }
        if (bcc != null && !bcc.isBlank()) {
            mime.append("Bcc: ").append(bcc).append("\r\n");
        }
        mime.append("Subject: ").append(subject).append("\r\n");
        mime.append("MIME-Version: 1.0\r\n");
        mime.append("Content-Type: ")
                .append(html ? "text/html" : "text/plain")
                .append("; charset=\"UTF-8\"\r\n");
        mime.append("\r\n");
        mime.append(body != null ? body : "");
        return mime.toString();
    }

    private String sanitizeHeader(String value) {
        if (value == null) {
            return null;
        }
        // Prevent SMTP/MIME header injection via CR/LF
        return value.replace("\r", "").replace("\n", "").strip();
    }

    private String nullIfBlank(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }

    private String extractGoogleErrorMessage(String responseBody) {
        if (responseBody == null || responseBody.isBlank()) {
            return "No error details returned by Google";
        }
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            String msg = root.path("error").path("message").asString("");
            if (!msg.isBlank()) {
                return msg;
            }
            return root.path("error_description").asString("Unknown Google API error");
        } catch (RuntimeException ex) {
            return "Unreadable error response from Google API";
        }
    }
}
