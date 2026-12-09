package com.electronics.backend.service;

import com.electronics.backend.dto.PasswordResetRequest;
import com.electronics.backend.entity.PasswordResetToken;
import com.electronics.backend.entity.User;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.exception.InvalidPasswordResetTokenException;
import com.electronics.backend.repository.PasswordResetTokenRepository;
import com.electronics.backend.repository.UserRepository;
import com.electronics.backend.repository.UserSessionRepository;
import com.electronics.backend.security.TokenGenerator;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;

@Service
public class PasswordResetService {

    private static final int MAX_RESET_ATTEMPTS = 5;

    private static final Duration RATE_LIMIT_WINDOW =
            Duration.ofMinutes(15);

    private static final Duration RATE_LIMIT_LOCK =
            Duration.ofMinutes(15);

    private static final String RATE_LIMIT_PREFIX =
            "AUTH_RATE_LIMIT:v1:RESET_PASSWORD_ACCOUNT:";

    private final PasswordResetTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final UserSessionRepository sessionRepository;
    private final TokenGenerator tokenGenerator;
    private final PasswordEncoder passwordEncoder;
    private final AuthRateLimitService authRateLimitService;

    public PasswordResetService(
            PasswordResetTokenRepository tokenRepository,
            UserRepository userRepository,
            UserSessionRepository sessionRepository,
            TokenGenerator tokenGenerator,
            PasswordEncoder passwordEncoder,
            AuthRateLimitService authRateLimitService
    ) {
        this.tokenRepository = tokenRepository;
        this.userRepository = userRepository;
        this.sessionRepository = sessionRepository;
        this.tokenGenerator = tokenGenerator;
        this.passwordEncoder = passwordEncoder;
        this.authRateLimitService = authRateLimitService;
    }

    @Transactional
    public void resetPassword(PasswordResetRequest request) {

        String rawToken = request.token();

        if (rawToken == null || rawToken.isBlank()) {
            throw new InvalidPasswordResetTokenException(
                    "Invalid or expired password reset token"
            );
        }

        String tokenHash = tokenGenerator.hashToken(rawToken);

        /*
         * First read token without locking.
         * This identifies the associated user.
         */
        PasswordResetToken initialToken =
                tokenRepository.findByTokenHash(tokenHash)
                        .orElseThrow(() ->
                                new InvalidPasswordResetTokenException(
                                        "Invalid or expired password reset token"
                                )
                        );

        Long userId = initialToken.getUser().getId();

        /*
         * Consistent lock order:
         * 1. User
         * 2. Reset token
         *
         * This avoids the User -> Token / Token -> User
         * lock-order conflict with Forgot Password.
         */
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() ->
                        new InvalidPasswordResetTokenException(
                                "Invalid or expired password reset token"
                        )
                );

        PasswordResetToken resetToken =
                tokenRepository.findByTokenHashForUpdate(tokenHash)
                        .orElseThrow(() ->
                                new InvalidPasswordResetTokenException(
                                        "Invalid or expired password reset token"
                                )
                        );

        LocalDateTime now = LocalDateTime.now();

        // Recheck token after acquiring its database lock.
        if (resetToken.getUsedAt() != null
                || resetToken.getExpiresAt() == null
                || !resetToken.getExpiresAt().isAfter(now)
                || !resetToken.getUser().getId().equals(user.getId())) {

            throw new InvalidPasswordResetTokenException(
                    "Invalid or expired password reset token"
            );
        }

        // Do not reset disabled or unverified accounts.
        if (user.getAccountStatus() != AccountStatus.ACTIVE
                || user.getEmailVerifiedAt() == null) {

            throw new InvalidPasswordResetTokenException(
                    "Invalid or expired password reset token"
            );
        }

        String rateLimitIdentifier =
                RATE_LIMIT_PREFIX + user.getEmail();

        boolean allowed = authRateLimitService.allowRequest(
                rateLimitIdentifier,
                MAX_RESET_ATTEMPTS,
                RATE_LIMIT_WINDOW,
                RATE_LIMIT_LOCK
        );

        if (!allowed) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Too many password reset attempts. Please try again later."
            );
        }

        String newPassword = request.newPassword();

        if (newPassword == null || newPassword.isBlank()) {
            throw new IllegalArgumentException(
                    "New password is required"
            );
        }

        int passwordBytes = newPassword
                .getBytes(StandardCharsets.UTF_8)
                .length;

        if (passwordBytes > 72) {
            throw new IllegalArgumentException(
                    "Password exceeds the maximum BCrypt byte limit"
            );
        }

        if (passwordEncoder.matches(
                newPassword,
                user.getPasswordHash()
        )) {
            throw new IllegalArgumentException(
                    "New password must be different from current password"
            );
        }

        user.setPasswordHash(
                passwordEncoder.encode(newPassword)
        );
        user.setLocalPasswordSet(true);

        user.setPasswordChangedAt(now);
        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);

        int currentVersion = user.getTokenVersion() == null
                ? 0
                : user.getTokenVersion();

        if (currentVersion == Integer.MAX_VALUE) {
            throw new IllegalStateException(
                    "User token version limit reached"
            );
        }

        user.setTokenVersion(currentVersion + 1);

        resetToken.setUsedAt(now);

        sessionRepository.revokeAllActiveSessionsByUserId(
                user.getId(),
                now
        );

        /*
         * Do not clear rate-limit state here.
         * AuthRateLimitService.clearAttempts() uses REQUIRES_NEW,
         * which could commit even if this transaction rolls back.
         * The rate-limit window will expire naturally.
         */
    }
}