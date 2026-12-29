package com.mailmind.backend.security;

import com.mailmind.backend.entity.User;
import com.mailmind.backend.exception.UnauthorizedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * RFC 7519 HS256 JWT implementation using Java 21 standard library crypto (HmacSHA256).
 * Constant-time signature verification prevents timing side-channel attacks.
 */
@Service
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);
    private static final String HMAC_ALG = "HmacSHA256";
    private static final String ISSUER = "mailmind-api";
    private static final int MIN_SECRET_LENGTH = 32;

    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();

    private final ObjectMapper objectMapper;
    private final byte[] secretBytes;
    private final long expirationMillis;

    @Autowired
    public JwtService(
            ObjectMapper objectMapper,
            @Value("${jwt.secret:}") String configuredSecret,
            @Value("${jwt.expiration:86400000}") long expirationMillis
    ) {
        this.objectMapper = objectMapper;
        this.expirationMillis = expirationMillis > 0 ? expirationMillis : 86_400_000L;

        String secret = configuredSecret != null ? configuredSecret.strip() : "";
        if (secret.length() >= MIN_SECRET_LENGTH) {
            this.secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        } else if (secret.isEmpty()) {
            // Never use a weak hardcoded secret: generate an ephemeral CSPRNG key for local dev
            byte[] randomKey = new byte[32];
            new SecureRandom().nextBytes(randomKey);
            this.secretBytes = randomKey;
            log.warn("JWT_SECRET is not set. Using an ephemeral random key for this session. "
                    + "Set a 32+ character JWT_SECRET environment variable for persistent tokens and production.");
        } else {
            throw new IllegalStateException("JWT_SECRET must be at least " + MIN_SECRET_LENGTH + " characters long.");
        }
    }

    public String generateToken(User user) {
        long nowSeconds = Instant.now().getEpochSecond();
        long expSeconds = nowSeconds + (expirationMillis / 1000L);

        Map<String, Object> header = new LinkedHashMap<>();
        header.put("alg", "HS256");
        header.put("typ", "JWT");

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("iss", ISSUER);
        payload.put("sub", String.valueOf(user.getId()));
        payload.put("email", user.getEmail());
        payload.put("name", user.getFullName());
        payload.put("role", user.getRole());
        payload.put("iat", nowSeconds);
        payload.put("exp", expSeconds);
        payload.put("jti", UUID.randomUUID().toString());

        String encodedHeader = encodeJson(header);
        String encodedPayload = encodeJson(payload);
        String signingInput = encodedHeader + "." + encodedPayload;
        String signature = sign(signingInput);
        return signingInput + "." + signature;
    }

    public AuthenticatedUser parseAndValidate(String token) {
        if (token == null || token.isBlank()) {
            throw new UnauthorizedException("Missing authentication token");
        }

        String[] parts = token.strip().split("\\.");
        if (parts.length != 3) {
            throw new UnauthorizedException("Malformed authentication token");
        }

        String signingInput = parts[0] + "." + parts[1];
        String expectedSignature = sign(signingInput);
        if (!MessageDigest.isEqual(
                expectedSignature.getBytes(StandardCharsets.UTF_8),
                parts[2].getBytes(StandardCharsets.UTF_8)
        )) {
            throw new UnauthorizedException("Invalid authentication token signature");
        }

        try {
            String headerJson = new String(URL_DECODER.decode(parts[0]), StandardCharsets.UTF_8);
            JsonNode header = objectMapper.readTree(headerJson);
            if (!"HS256".equals(header.path("alg").asString(""))) {
                throw new UnauthorizedException("Unsupported token algorithm");
            }

            String payloadJson = new String(URL_DECODER.decode(parts[1]), StandardCharsets.UTF_8);
            JsonNode payload = objectMapper.readTree(payloadJson);

            if (!ISSUER.equals(payload.path("iss").asString(""))) {
                throw new UnauthorizedException("Invalid token issuer");
            }

            long exp = payload.path("exp").asLong(0L);
            if (exp <= Instant.now().getEpochSecond()) {
                throw new UnauthorizedException("Authentication token has expired. Please log in again.");
            }

            String sub = payload.path("sub").asString("");
            Long userId = Long.parseLong(sub);
            String email = payload.path("email").asString("");
            String name = payload.path("name").asString("");
            String role = payload.path("role").asString("USER");

            return new AuthenticatedUser(userId, email, name, role);
        } catch (UnauthorizedException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new UnauthorizedException("Invalid authentication token");
        }
    }

    public long getExpirationMillis() {
        return expirationMillis;
    }

    private String encodeJson(Map<String, Object> map) {
        String json = objectMapper.writeValueAsString(map);
        return URL_ENCODER.encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    private String sign(String signingInput) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALG);
            mac.init(new SecretKeySpec(secretBytes, HMAC_ALG));
            byte[] sig = mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8));
            return URL_ENCODER.encodeToString(sig);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("JWT signing failed", ex);
        }
    }
}
