package com.electronics.backend.service;

import com.electronics.backend.entity.AuthRateLimit;
import com.electronics.backend.repository.AuthRateLimitRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;

@Service
public class AuthRateLimitService {

    private final AuthRateLimitRepository repository;

    public AuthRateLimitService(
            AuthRateLimitRepository repository
    ) {
        this.repository = repository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean allowRequest(
            String identifier,
            int maxAttempts,
            Duration window,
            Duration lockDuration
    ) {

        validateConfiguration(
                identifier,
                maxAttempts,
                window,
                lockDuration
        );

        LocalDateTime now = LocalDateTime.now();

        String hash = hashIdentifier(identifier);

        repository.insertIfAbsent(hash, now);

        AuthRateLimit record = repository
                .findByHashForUpdate(hash)
                .orElseThrow(() -> new IllegalStateException(
                        "Unable to initialize authentication rate limit"
                ));

        // Check existing lock.
        if (record.getLockedUntil() != null) {

            if (record.getLockedUntil().isAfter(now)) {
                return false;
            }

            // Lock expired.
            record.setLockedUntil(null);
            record.setAttemptCount(0);
            record.setWindowStartedAt(now);
        }

        // Reset expired attempt window.
        if (!record.getWindowStartedAt()
                .plus(window)
                .isAfter(now)) {

            record.setAttemptCount(0);
            record.setWindowStartedAt(now);
        }

        // Count current request.
        record.setAttemptCount(
                record.getAttemptCount() + 1
        );

        // Lock after exceeding the allowed attempts.
        if (record.getAttemptCount() > maxAttempts) {

            record.setLockedUntil(
                    now.plus(lockDuration)
            );

            return false;
        }

        return true;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void clearAttempts(String identifier) {

        if (identifier == null || identifier.isBlank()) {
            return;
        }

        String hash = hashIdentifier(identifier);

        repository.deleteByIdentifierHash(hash);
    }

    private void validateConfiguration(
            String identifier,
            int maxAttempts,
            Duration window,
            Duration lockDuration
    ) {

        if (identifier == null || identifier.isBlank()) {
            throw new IllegalArgumentException(
                    "Rate-limit identifier is required"
            );
        }

        if (maxAttempts < 1
                || window == null
                || window.isZero()
                || window.isNegative()
                || lockDuration == null
                || lockDuration.isZero()
                || lockDuration.isNegative()) {

            throw new IllegalArgumentException(
                    "Invalid rate-limit configuration"
            );
        }
    }

    private String hashIdentifier(String identifier) {

        try {

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    identifier.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException exception) {

            throw new IllegalStateException(
                    "SHA-256 is unavailable",
                    exception
            );
        }
    }
}