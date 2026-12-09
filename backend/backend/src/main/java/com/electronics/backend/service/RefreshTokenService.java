package com.electronics.backend.service;

import com.electronics.backend.config.JwtProperties;
import com.electronics.backend.dto.RefreshTokenRequest;
import com.electronics.backend.dto.RefreshTokenResponse;
import com.electronics.backend.entity.User;
import com.electronics.backend.entity.UserSession;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.repository.UserSessionRepository;
import com.electronics.backend.security.JwtService;
import com.electronics.backend.security.TokenGenerator;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class RefreshTokenService {

    private final UserSessionRepository userSessionRepository;
    private final TokenGenerator tokenGenerator;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;

    public RefreshTokenService(
            UserSessionRepository userSessionRepository,
            TokenGenerator tokenGenerator,
            JwtService jwtService,
            JwtProperties jwtProperties
    ) {
        this.userSessionRepository = userSessionRepository;
        this.tokenGenerator = tokenGenerator;
        this.jwtService = jwtService;
        this.jwtProperties = jwtProperties;
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public RefreshTokenResponse refresh(
            RefreshTokenRequest request
    ) {

        // 1. Validate request.

        if (request == null
                || request.refreshToken() == null
                || request.refreshToken().isBlank()) {
            throw unauthorized();
        }

        String suppliedToken = request.refreshToken();

        // Prevent unnecessarily processing oversized input.

        if (suppliedToken.length() > 512) {
            throw unauthorized();
        }

        // 2. Validate session expiration configuration.

        long idleExpiration =
                jwtProperties.getIdleSessionExpiration();

        long absoluteExpiration =
                jwtProperties.getAbsoluteSessionExpiration();

        if (idleExpiration <= 0
                || absoluteExpiration <= 0
                || idleExpiration > absoluteExpiration) {

            throw new IllegalStateException(
                    "Invalid JWT session expiration configuration"
            );
        }

        // 3. Hash supplied refresh token.

        String tokenHash = tokenGenerator.hashToken(
                suppliedToken
        );

        // 4. Find and lock existing session.

        UserSession oldSession = userSessionRepository
                .findByRefreshTokenHashForUpdate(tokenHash)
                .orElseThrow(this::unauthorized);

        LocalDateTime now = LocalDateTime.now();

        // 5. Detect refresh token reuse.

        if (oldSession.getRevokedAt() != null) {

            userSessionRepository.revokeActiveSessionsByFamilyId(
                    oldSession.getFamilyId(),
                    now
            );

            throw unauthorized();
        }

        // 6. Check idle and absolute expiration.

        if (oldSession.getExpiresAt() == null
                || oldSession.getAbsoluteExpiresAt() == null
                || !oldSession.getExpiresAt().isAfter(now)
                || !oldSession.getAbsoluteExpiresAt().isAfter(now)) {

            oldSession.setRevokedAt(now);

            userSessionRepository.revokeActiveSessionsByFamilyId(
                    oldSession.getFamilyId(),
                    now
            );

            throw unauthorized();
        }

        // 7. Check account status.

        User user = oldSession.getUser();

        if (user == null
                || user.getAccountStatus() != AccountStatus.ACTIVE) {

            userSessionRepository.revokeActiveSessionsByFamilyId(
                    oldSession.getFamilyId(),
                    now
            );

            throw unauthorized();
        }

        // 8. Collect current database roles.

        Set<String> roles = user.getRoles()
                .stream()
                .map(role -> role.getName())
                .collect(Collectors.toSet());

        // 9. Generate new refresh token.

        String newRefreshToken = tokenGenerator.generateToken();

        // 10. Calculate new idle expiration.

        LocalDateTime absoluteExpiry =
                oldSession.getAbsoluteExpiresAt();

        LocalDateTime idleExpiry =
                now.plusSeconds(idleExpiration);

        // Idle expiry must never exceed absolute expiry.

        LocalDateTime newExpiry =
                idleExpiry.isBefore(absoluteExpiry)
                        ? idleExpiry
                        : absoluteExpiry;

        // 11. Create replacement session.

        UserSession newSession = new UserSession();

        newSession.setUser(user);

        newSession.setFamilyId(
                oldSession.getFamilyId()
        );

        newSession.setRefreshTokenHash(
                tokenGenerator.hashToken(newRefreshToken)
        );

        newSession.setExpiresAt(newExpiry);

        newSession.setAbsoluteExpiresAt(absoluteExpiry);

        newSession.setLastUsedAt(now);
        newSession.setDeviceLabel(oldSession.getDeviceLabel());
        newSession.setUserAgent(oldSession.getUserAgent());
        newSession.setIpAddress(oldSession.getIpAddress());

        // 12. Save replacement session first.

        UserSession savedSession =
                userSessionRepository.saveAndFlush(newSession);

        // 13. Revoke old session and link replacement.

        oldSession.setRevokedAt(now);

        oldSession.setLastUsedAt(now);

        oldSession.setReplacedBySessionId(
                savedSession.getId()
        );

        userSessionRepository.save(oldSession);

        // 14. Generate new access token.

        String newAccessToken = jwtService.generateAccessToken(
                user.getEmail(),
                roles,
                savedSession.getId(),
                user.getTokenVersion()
        );

        // 15. Return rotated tokens.

        return new RefreshTokenResponse(
                newAccessToken,
                newRefreshToken,
                "Bearer",
                jwtProperties.getAccessTokenExpiration()
        );
    }

    private ResponseStatusException unauthorized() {

        return new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Invalid or expired refresh token"
        );
    }
}