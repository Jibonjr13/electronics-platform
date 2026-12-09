package com.electronics.backend.service;

import com.electronics.backend.entity.PasswordResetToken;
import com.electronics.backend.entity.User;
import com.electronics.backend.repository.PasswordResetTokenRepository;
import com.electronics.backend.security.TokenGenerator;
import com.electronics.backend.exception.InvalidPasswordResetTokenException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class PasswordResetTokenService {

    private final PasswordResetTokenRepository tokenRepository;
    private final TokenGenerator tokenGenerator;

    public PasswordResetTokenService(
            PasswordResetTokenRepository tokenRepository,
            TokenGenerator tokenGenerator
    ) {
        this.tokenRepository = tokenRepository;
        this.tokenGenerator = tokenGenerator;
    }

    @Transactional
    public String createResetToken(User user) {

        if (user == null || user.getId() == null) {
            throw new IllegalArgumentException(
                    "A persisted user is required"
            );
        }

        LocalDateTime now = LocalDateTime.now();

        // Invalidate all previously unused tokens.
        tokenRepository.invalidateUnusedTokens(
                user.getId(),
                now
        );

        String rawToken = tokenGenerator.generateToken();

        String tokenHash = tokenGenerator.hashToken(rawToken);

        PasswordResetToken resetToken = new PasswordResetToken();

        resetToken.setUser(user);
        resetToken.setTokenHash(tokenHash);
        resetToken.setExpiresAt(now.plusMinutes(15));

        tokenRepository.save(resetToken);

        return rawToken;
    }

    @Transactional
    public User validateResetToken(String rawToken) {

        if (rawToken == null || rawToken.isBlank()) {
            throw new InvalidPasswordResetTokenException(
                    "Invalid or expired password reset token"
            );
        }

        String tokenHash = tokenGenerator.hashToken(rawToken);

        PasswordResetToken resetToken =
                tokenRepository.findByTokenHashForUpdate(tokenHash)
                        .orElseThrow(() ->
                                new InvalidPasswordResetTokenException(
                                        "Invalid or expired password reset token"
                                )
                        );

        if (resetToken.getUsedAt() != null
                || resetToken.getExpiresAt() == null
                || !resetToken.getExpiresAt().isAfter(LocalDateTime.now())) {

            throw new InvalidPasswordResetTokenException(
                    "Invalid or expired password reset token"
            );
        }

        return resetToken.getUser();
    }
}