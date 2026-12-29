package com.mailmind.backend.service;

import com.mailmind.backend.dto.ConnectedEmailAccountResponseDTO;
import com.mailmind.backend.dto.GoogleOAuthUrlResponseDTO;
import com.mailmind.backend.entity.ConnectedEmailAccount;
import com.mailmind.backend.entity.User;
import com.mailmind.backend.exception.EmailSendException;
import com.mailmind.backend.exception.ForbiddenException;
import com.mailmind.backend.exception.ResourceNotFoundException;
import com.mailmind.backend.exception.UnauthorizedException;
import com.mailmind.backend.repository.ConnectedEmailAccountRepository;
import com.mailmind.backend.repository.UserRepository;
import com.mailmind.backend.security.OAuthStateService;
import com.mailmind.backend.security.TokenEncryptionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
public class GmailOAuthService {

    public static final String GMAIL_SEND_SCOPE = "https://www.googleapis.com/auth/gmail.send";
    private static final String OAUTH_SCOPES = "openid email " + GMAIL_SEND_SCOPE;
    private static final String GOOGLE_AUTH_URL = "https://accounts.google.com/o/oauth2/v2/auth";
    private static final String GOOGLE_TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final String GOOGLE_USERINFO_URL = "https://openidconnect.googleapis.com/v1/userinfo";
    private static final String GOOGLE_REVOKE_URL = "https://oauth2.googleapis.com/revoke";

    private final ConnectedEmailAccountRepository accountRepository;
    private final UserRepository userRepository;
    private final TokenEncryptionService encryptionService;
    private final OAuthStateService stateService;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    private final String clientId;
    private final String clientSecret;
    private final String redirectUri;
    private final String frontendUrl;

    @Autowired
    public GmailOAuthService(
            ConnectedEmailAccountRepository accountRepository,
            UserRepository userRepository,
            TokenEncryptionService encryptionService,
            OAuthStateService stateService,
            ObjectMapper objectMapper,
            @Value("${google.oauth.client-id:}") String clientId,
            @Value("${google.oauth.client-secret:}") String clientSecret,
            @Value("${google.oauth.redirect-uri:http://localhost:8080/api/email-accounts/google/callback}") String redirectUri,
            @Value("${mailmind.frontend-url:http://localhost:5173}") String frontendUrl
    ) {
        this(
                accountRepository,
                userRepository,
                encryptionService,
                stateService,
                objectMapper,
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build(),
                clientId,
                clientSecret,
                redirectUri,
                frontendUrl
        );
    }

    GmailOAuthService(
            ConnectedEmailAccountRepository accountRepository,
            UserRepository userRepository,
            TokenEncryptionService encryptionService,
            OAuthStateService stateService,
            ObjectMapper objectMapper,
            HttpClient httpClient,
            String clientId,
            String clientSecret,
            String redirectUri,
            String frontendUrl
    ) {
        this.accountRepository = accountRepository;
        this.userRepository = userRepository;
        this.encryptionService = encryptionService;
        this.stateService = stateService;
        this.objectMapper = objectMapper;
        this.httpClient = httpClient;
        this.clientId = clientId != null ? clientId.strip() : "";
        this.clientSecret = clientSecret != null ? clientSecret.strip() : "";
        this.redirectUri = redirectUri != null ? redirectUri.strip() : "";
        this.frontendUrl = frontendUrl != null ? frontendUrl.strip().replaceAll("/+$", "") : "http://localhost:5173";
    }

    public boolean isConfigured() {
        return !clientId.isEmpty() && !clientSecret.isEmpty() && !redirectUri.isEmpty();
    }

    public String getFrontendRedirectBase() {
        return frontendUrl;
    }

    public GoogleOAuthUrlResponseDTO buildAuthorizationUrl(Long userId) {
        if (!isConfigured()) {
            return new GoogleOAuthUrlResponseDTO(
                    false,
                    null,
                    "Google OAuth is not configured on the backend. Set GOOGLE_CLIENT_ID, GOOGLE_CLIENT_SECRET, and GOOGLE_REDIRECT_URI."
            );
        }

        String state = stateService.createState(userId);
        String url = GOOGLE_AUTH_URL
                + "?client_id=" + encode(clientId)
                + "&redirect_uri=" + encode(redirectUri)
                + "&response_type=code"
                + "&scope=" + encode(OAUTH_SCOPES)
                + "&access_type=offline"
                + "&prompt=consent"
                + "&include_granted_scopes=true"
                + "&state=" + encode(state);

        return new GoogleOAuthUrlResponseDTO(
                true,
                url,
                "Redirect the user to Google to connect their own Gmail account."
        );
    }

    @Transactional
    public ConnectedEmailAccountResponseDTO handleCallback(String code, String state, String oauthError) {
        if (oauthError != null && !oauthError.isBlank()) {
            throw new EmailSendException(
                    HttpStatus.BAD_REQUEST,
                    "Google authorization was cancelled or denied."
            );
        }

        Long ownerId = stateService.consumeAndValidate(state)
                .orElseThrow(() -> new UnauthorizedException(
                        "Invalid or expired OAuth state parameter. Please try connecting Gmail again."
                ));

        if (!isConfigured()) {
            throw new EmailSendException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Google OAuth credentials are not configured on the backend."
            );
        }

        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Missing authorization code from Google.");
        }

        User owner = userRepository.findById(ownerId)
                .orElseThrow(() -> new UnauthorizedException("User account no longer exists."));

        JsonNode tokenJson = exchangeAuthorizationCode(code.strip());
        String accessToken = tokenJson.path("access_token").asString("");
        String refreshToken = tokenJson.path("refresh_token").asString("");
        String scope = tokenJson.path("scope").asString(OAUTH_SCOPES);
        long expiresIn = tokenJson.path("expires_in").asLong(3600L);

        if (accessToken.isBlank()) {
            throw new EmailSendException(HttpStatus.BAD_GATEWAY, "Google did not return an access token.");
        }

        String gmailAddress = fetchGoogleEmailAddress(accessToken);

        ConnectedEmailAccount account = accountRepository
                .findByOwnerIdAndEmailAddressIgnoreCase(ownerId, gmailAddress)
                .orElseGet(ConnectedEmailAccount::new);

        account.setOwner(owner);
        account.setProvider("GMAIL");
        account.setEmailAddress(gmailAddress.toLowerCase(Locale.ENGLISH));
        account.setEncryptedAccessToken(encryptionService.encrypt(accessToken));
        if (!refreshToken.isBlank()) {
            account.setEncryptedRefreshToken(encryptionService.encrypt(refreshToken));
        }
        account.setTokenExpiresAt(LocalDateTime.now().plusSeconds(Math.max(60L, expiresIn - 60L)));
        account.setScope(scope);
        account.setStatus("CONNECTED");

        return ConnectedEmailAccountResponseDTO.fromEntity(accountRepository.save(account));
    }

    @Transactional(readOnly = true)
    public List<ConnectedEmailAccountResponseDTO> listAccounts(Long ownerId) {
        return accountRepository.findByOwnerIdOrderByConnectedAtDesc(ownerId)
                .stream()
                .map(ConnectedEmailAccountResponseDTO::fromEntity)
                .toList();
    }

    @Transactional
    public void disconnectAccount(Long ownerId, Long accountId) {
        ConnectedEmailAccount account = findOwnedAccountOrThrow(ownerId, accountId);

        // Best-effort revocation at Google so the user's grant is cleaned up on Google's side too
        String tokenToRevoke = account.getEncryptedRefreshToken() != null
                ? account.getEncryptedRefreshToken()
                : account.getEncryptedAccessToken();
        if (tokenToRevoke != null) {
            try {
                revokeToken(encryptionService.decrypt(tokenToRevoke));
            } catch (RuntimeException ignored) {
                // Always proceed with local disconnection even if Google revoke fails or key rotated
            }
        }

        account.setEncryptedAccessToken(null);
        account.setEncryptedRefreshToken(null);
        account.setTokenExpiresAt(null);
        account.setStatus("DISCONNECTED");
        accountRepository.save(account);
    }

    @Transactional(noRollbackFor = EmailSendException.class)
    public String getValidAccessToken(ConnectedEmailAccount account) {
        if (!"CONNECTED".equals(account.getStatus())) {
            throw new EmailSendException(
                    HttpStatus.FAILED_DEPENDENCY,
                    "This Gmail account is disconnected or requires re-authorization. Please reconnect Gmail in Settings."
            );
        }

        boolean expired = account.getTokenExpiresAt() == null
                || account.getTokenExpiresAt().isBefore(LocalDateTime.now().plusSeconds(30));

        if (!expired && account.getEncryptedAccessToken() != null) {
            return encryptionService.decrypt(account.getEncryptedAccessToken());
        }

        return refreshAccessToken(account);
    }

    @Transactional(noRollbackFor = EmailSendException.class)
    public String refreshAccessToken(ConnectedEmailAccount account) {
        if (account.getEncryptedRefreshToken() == null || account.getEncryptedRefreshToken().isBlank()) {
            markReauthRequired(account);
            throw new EmailSendException(
                    HttpStatus.FAILED_DEPENDENCY,
                    "Gmail access token expired and no refresh token is available. Please reconnect Gmail."
            );
        }
        if (!isConfigured()) {
            throw new EmailSendException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "Google OAuth credentials are not configured on the backend."
            );
        }

        String refreshToken = encryptionService.decrypt(account.getEncryptedRefreshToken());
        String form = "client_id=" + encode(clientId)
                + "&client_secret=" + encode(clientSecret)
                + "&refresh_token=" + encode(refreshToken)
                + "&grant_type=refresh_token";

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(GOOGLE_TOKEN_URL))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 400 || response.statusCode() == 401) {
                markReauthRequired(account);
                throw new EmailSendException(
                        HttpStatus.FAILED_DEPENDENCY,
                        "Gmail authorization was revoked or expired. Please reconnect your Gmail account in Settings."
                );
            }
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new EmailSendException(
                        HttpStatus.BAD_GATEWAY,
                        "Failed to refresh Gmail access token (HTTP " + response.statusCode() + ")."
                );
            }

            JsonNode json = objectMapper.readTree(response.body());
            String newAccessToken = json.path("access_token").asString("");
            long expiresIn = json.path("expires_in").asLong(3600L);
            if (newAccessToken.isBlank()) {
                throw new EmailSendException(HttpStatus.BAD_GATEWAY, "Google did not return a refreshed access token.");
            }

            account.setEncryptedAccessToken(encryptionService.encrypt(newAccessToken));
            account.setTokenExpiresAt(LocalDateTime.now().plusSeconds(Math.max(60L, expiresIn - 60L)));
            account.setStatus("CONNECTED");
            accountRepository.save(account);
            return newAccessToken;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new EmailSendException(HttpStatus.BAD_GATEWAY, "Gmail token refresh was interrupted.");
        } catch (IOException ex) {
            throw new EmailSendException(HttpStatus.BAD_GATEWAY, "Network error while refreshing Gmail token.");
        }
    }

    @Transactional
    public void markReauthRequired(ConnectedEmailAccount account) {
        account.setStatus("REAUTH_REQUIRED");
        accountRepository.save(account);
    }

    public ConnectedEmailAccount findOwnedAccountOrThrow(Long ownerId, Long accountId) {
        ConnectedEmailAccount account = accountRepository.findById(accountId)
                .orElseThrow(() -> new ResourceNotFoundException("Connected email account not found with id: " + accountId));
        if (account.getOwner() == null || !account.getOwner().getId().equals(ownerId)) {
            throw new ForbiddenException("You do not have permission to access this email account");
        }
        return account;
    }

    private JsonNode exchangeAuthorizationCode(String code) {
        String form = "code=" + encode(code)
                + "&client_id=" + encode(clientId)
                + "&client_secret=" + encode(clientSecret)
                + "&redirect_uri=" + encode(redirectUri)
                + "&grant_type=authorization_code";

        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(GOOGLE_TOKEN_URL))
                    .timeout(Duration.ofSeconds(15))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(form))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new EmailSendException(
                        HttpStatus.BAD_GATEWAY,
                        "Failed to exchange Google authorization code (HTTP " + response.statusCode() + ")."
                );
            }
            return objectMapper.readTree(response.body());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new EmailSendException(HttpStatus.BAD_GATEWAY, "Google OAuth token exchange was interrupted.");
        } catch (IOException ex) {
            throw new EmailSendException(HttpStatus.BAD_GATEWAY, "Network error during Google OAuth token exchange.");
        }
    }

    private String fetchGoogleEmailAddress(String accessToken) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(GOOGLE_USERINFO_URL))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + accessToken)
                    .GET()
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new EmailSendException(
                        HttpStatus.BAD_GATEWAY,
                        "Could not verify the connected Gmail email address from Google."
                );
            }
            JsonNode info = objectMapper.readTree(response.body());
            String email = info.path("email").asString("").strip().toLowerCase(Locale.ENGLISH);
            if (email.isBlank()) {
                throw new EmailSendException(HttpStatus.BAD_GATEWAY, "Google account email address was missing.");
            }
            return email;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new EmailSendException(HttpStatus.BAD_GATEWAY, "Google userinfo request was interrupted.");
        } catch (IOException ex) {
            throw new EmailSendException(HttpStatus.BAD_GATEWAY, "Network error while fetching Google account info.");
        }
    }

    /**
     * Best-effort revocation of stored Google OAuth tokens for a connected account.
     * Never throws and never logs sensitive tokens or credentials.
     */
    public void revokeAccountTokensSafely(ConnectedEmailAccount account) {
        String tokenToRevoke = account.getEncryptedRefreshToken() != null
                ? account.getEncryptedRefreshToken()
                : account.getEncryptedAccessToken();
        if (tokenToRevoke != null && !tokenToRevoke.isBlank()) {
            try {
                revokeToken(encryptionService.decrypt(tokenToRevoke));
            } catch (RuntimeException ignored) {
                // Account deletion must proceed even if Google revocation fails or key changed
            }
        }
        account.setEncryptedAccessToken(null);
        account.setEncryptedRefreshToken(null);
        account.setTokenExpiresAt(null);
        account.setStatus("DISCONNECTED");
    }

    private void revokeToken(String rawToken) {
        try {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(GOOGLE_REVOKE_URL + "?token=" + encode(rawToken)))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.noBody())
                    .build();
            httpClient.send(request, HttpResponse.BodyHandlers.discarding());
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } catch (IOException ignored) {
            // Best-effort revoke
        }
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
