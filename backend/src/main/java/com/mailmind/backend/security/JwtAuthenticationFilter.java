package com.mailmind.backend.security;

import com.mailmind.backend.config.CorsConfig;
import com.mailmind.backend.exception.ApiErrorResponse;
import com.mailmind.backend.exception.UnauthorizedException;
import com.mailmind.backend.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";
    private static final Set<String> PUBLIC_PATHS = Set.of(
            "/api/health",
            "/api/auth/register",
            "/api/auth/login",
            "/api/email-accounts/google/callback"
    );

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;
    private final Set<String> allowedOrigins;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            UserRepository userRepository,
            ObjectMapper objectMapper,
            @Value("${cors.allowed-origins:" + CorsConfig.DEFAULT_ALLOWED_ORIGINS + "}") String allowedOriginsCsv
    ) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
        this.allowedOrigins = new HashSet<>(CorsConfig.parseAllowedOrigins(allowedOriginsCsv));
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String path = request.getRequestURI();

        // Allow non-API paths, CORS preflight OPTIONS requests, and explicit public endpoints
        if (!path.startsWith("/api/")
                || "OPTIONS".equalsIgnoreCase(request.getMethod())
                || PUBLIC_PATHS.contains(path)) {
            filterChain.doFilter(request, response);
            return;
        }

        String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authHeader == null || !authHeader.startsWith(BEARER_PREFIX)) {
            writeUnauthorized(request, response, "Authentication is required. Please log in.");
            return;
        }

        String token = authHeader.substring(BEARER_PREFIX.length()).strip();
        try {
            AuthenticatedUser user = jwtService.parseAndValidate(token);
            // Immediately reject JWTs belonging to deleted or nonexistent user accounts
            if (!userRepository.existsById(user.id())) {
                writeUnauthorized(request, response, "This account no longer exists. Please sign in again.");
                return;
            }
            request.setAttribute(CurrentUserProvider.REQUEST_ATTRIBUTE, user);
            filterChain.doFilter(request, response);
        } catch (UnauthorizedException ex) {
            writeUnauthorized(request, response, ex.getMessage());
        }
    }

    private void writeUnauthorized(
            HttpServletRequest request,
            HttpServletResponse response,
            String message
    ) throws IOException {
        // Ensure CORS headers are present on 401 responses so browser clients can read the error
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (origin != null && allowedOrigins.contains(origin.replaceAll("/+$", ""))) {
            response.setHeader("Access-Control-Allow-Origin", origin);
            response.setHeader("Access-Control-Allow-Credentials", "true");
            response.setHeader("Vary", "Origin");
        }

        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        ApiErrorResponse error = new ApiErrorResponse(
                LocalDateTime.now(),
                HttpStatus.UNAUTHORIZED.value(),
                HttpStatus.UNAUTHORIZED.getReasonPhrase(),
                message,
                request.getRequestURI(),
                null
        );
        response.getWriter().write(objectMapper.writeValueAsString(error));
    }
}
