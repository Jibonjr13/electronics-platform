package com.electronics.backend.service;

import com.electronics.backend.dto.RefreshTokenRequest;
import com.electronics.backend.entity.User;
import com.electronics.backend.repository.UserRepository;
import com.electronics.backend.repository.UserSessionRepository;
import com.electronics.backend.security.TokenGenerator;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Locale;

@Service
public class LogoutService {

    private final UserSessionRepository userSessionRepository;
    private final UserRepository userRepository;
    private final TokenGenerator tokenGenerator;

    public LogoutService(
            UserSessionRepository userSessionRepository,
            UserRepository userRepository,
            TokenGenerator tokenGenerator
    ) {
        this.userSessionRepository = userSessionRepository;
        this.userRepository = userRepository;
        this.tokenGenerator = tokenGenerator;
    }

    // Logout current device
    @Transactional
    public void logout(RefreshTokenRequest request) {

        String tokenHash = tokenGenerator.hashToken(
                request.refreshToken()
        );

        userSessionRepository
                .findByRefreshTokenHashForUpdate(tokenHash)
                .ifPresent(session -> {

                    if (session.getRevokedAt() == null) {
                        session.setRevokedAt(LocalDateTime.now());
                        userSessionRepository.save(session);
                    }
                });
    }

    // Logout all devices
    @Transactional
    public void logoutAll(String authenticatedEmail) {

        String email = authenticatedEmail
                .trim()
                .toLowerCase(Locale.ROOT);

        User user = userRepository.findByEmailForUpdate(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Authenticated user not found"
                ));

        int currentVersion = user.getTokenVersion() == null
                ? 0
                : user.getTokenVersion();

        if (currentVersion == Integer.MAX_VALUE) {
            throw new IllegalStateException(
                    "User token version limit reached"
            );
        }

        user.setTokenVersion(currentVersion + 1);

        LocalDateTime now = LocalDateTime.now();

        userSessionRepository.revokeAllActiveSessionsByUserId(
                user.getId(),
                now
        );

        userRepository.save(user);
    }
}