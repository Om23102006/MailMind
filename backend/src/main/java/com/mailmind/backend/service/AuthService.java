package com.mailmind.backend.service;

import com.mailmind.backend.dto.AuthResponseDTO;
import com.mailmind.backend.dto.LoginRequestDTO;
import com.mailmind.backend.dto.RegisterRequestDTO;
import com.mailmind.backend.dto.UserResponseDTO;
import com.mailmind.backend.entity.User;
import com.mailmind.backend.exception.ConflictException;
import com.mailmind.backend.exception.UnauthorizedException;
import com.mailmind.backend.repository.UserRepository;
import com.mailmind.backend.security.JwtService;
import com.mailmind.backend.security.PasswordService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordService passwordService;
    private final JwtService jwtService;

    public AuthService(
            UserRepository userRepository,
            PasswordService passwordService,
            JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.passwordService = passwordService;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponseDTO register(RegisterRequestDTO request) {
        String normalizedEmail = request.email().strip().toLowerCase(Locale.ENGLISH);
        String fullName = request.fullName().strip();

        if (!request.password().equals(request.confirmPassword())) {
            throw new IllegalArgumentException("Password and confirm password do not match");
        }
        validatePasswordStrength(request.password());

        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email address already exists");
        }

        User user = new User();
        user.setFullName(fullName);
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordService.hash(request.password()));
        user.setRole("USER");

        User saved = userRepository.save(user);
        String token = jwtService.generateToken(saved);
        return new AuthResponseDTO(
                token,
                "Bearer",
                jwtService.getExpirationMillis(),
                UserResponseDTO.fromEntity(saved)
        );
    }

    @Transactional(readOnly = true)
    public AuthResponseDTO login(LoginRequestDTO request) {
        String normalizedEmail = request.email().strip().toLowerCase(Locale.ENGLISH);

        User user = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));

        if (!passwordService.verify(request.password(), user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid email or password");
        }

        String token = jwtService.generateToken(user);
        return new AuthResponseDTO(
                token,
                "Bearer",
                jwtService.getExpirationMillis(),
                UserResponseDTO.fromEntity(user)
        );
    }

    @Transactional(readOnly = true)
    public UserResponseDTO getCurrentUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new UnauthorizedException("Authenticated user account no longer exists"));
        return UserResponseDTO.fromEntity(user);
    }

    private void validatePasswordStrength(String password) {
        boolean hasUpper = password.chars().anyMatch(Character::isUpperCase);
        boolean hasLower = password.chars().anyMatch(Character::isLowerCase);
        boolean hasDigit = password.chars().anyMatch(Character::isDigit);

        if (password.length() < 8 || !hasUpper || !hasLower || !hasDigit) {
            throw new IllegalArgumentException(
                    "Password must be at least 8 characters and include uppercase, lowercase, and a number"
            );
        }
    }
}
