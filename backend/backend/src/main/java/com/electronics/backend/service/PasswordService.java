package com.electronics.backend.service;

import com.electronics.backend.dto.ChangePasswordRequest;
import com.electronics.backend.entity.User;
import com.electronics.backend.repository.UserRepository;
import com.electronics.backend.repository.UserSessionRepository;

import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Locale;

@Service
public class PasswordService {

    private final UserRepository userRepository;
    private final UserSessionRepository userSessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final AppNotificationService appNotificationService;

    public PasswordService(
            UserRepository userRepository,
            UserSessionRepository userSessionRepository,
            PasswordEncoder passwordEncoder,
            AppNotificationService appNotificationService
    ) {
        this.userRepository = userRepository;
        this.userSessionRepository = userSessionRepository;
        this.passwordEncoder = passwordEncoder;
        this.appNotificationService = appNotificationService;
    }

    @Transactional
    public void changePassword(
            String email,
            ChangePasswordRequest request
    ) {

        String normalizedEmail = email
                .trim()
                .toLowerCase(Locale.ROOT);

        User user = userRepository
                .findByEmailForUpdate(normalizedEmail)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "User not found"
                        )
                );

        // Validate current password byte length
        int currentPasswordBytes = request.currentPassword()
                .getBytes(StandardCharsets.UTF_8)
                .length;

        if (currentPasswordBytes > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Current password exceeds BCrypt's 72-byte limit"
            );
        }

        // Validate new password byte length
        int newPasswordBytes = request.newPassword()
                .getBytes(StandardCharsets.UTF_8)
                .length;

        if (newPasswordBytes > 72) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Password exceeds BCrypt's 72-byte limit"
            );
        }

        // Verify current password
        if (!passwordEncoder.matches(
                request.currentPassword(),
                user.getPasswordHash()
        )) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Current password is incorrect"
            );
        }

        // Prevent reusing the current password
        if (passwordEncoder.matches(
                request.newPassword(),
                user.getPasswordHash()
        )) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "New password must be different from current password"
            );
        }

        LocalDateTime now = LocalDateTime.now();

        // Update password
        user.setPasswordHash(
                passwordEncoder.encode(request.newPassword())
        );

        user.setPasswordChangedAt(now);
        user.setLocalPasswordSet(true);

        // Increment token version to invalidate existing access tokens
        int currentVersion = user.getTokenVersion() == null
                ? 0
                : user.getTokenVersion();

        if (currentVersion == Integer.MAX_VALUE) {
            throw new IllegalStateException(
                    "User token version limit reached"
            );
        }

        user.setTokenVersion(currentVersion + 1);

        userRepository.save(user);
        appNotificationService.create(user.getId(), null, "PASSWORD_CHANGED", "Your password was changed",
                "Your account password was changed successfully. If you did not make this change, contact support.",
                "/account", "password-changed:" + user.getId() + ":" + now.toEpochSecond(java.time.ZoneOffset.UTC));

        // Revoke all active refresh-token sessions
        userSessionRepository.revokeAllActiveSessionsByUserId(
                user.getId(),
                now
        );
    }
}