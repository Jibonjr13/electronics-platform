package com.electronics.backend.service;

import com.electronics.backend.entity.EmailVerificationToken;
import com.electronics.backend.entity.User;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.repository.EmailVerificationTokenRepository;
import com.electronics.backend.repository.UserRepository;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.Locale;

@Service
public class EmailVerificationTokenService {

    private static final int OTP_EXPIRY_MINUTES = 5;

    private static final int MAX_ATTEMPTS = 5;

    private static final int RESEND_COOLDOWN_SECONDS = 60;

    private static final int VERIFY_RATE_LIMIT_MAX_ATTEMPTS = 10;

    private static final int RESEND_RATE_LIMIT_MAX_ATTEMPTS = 5;

    private static final Duration VERIFY_RATE_LIMIT_WINDOW =
            Duration.ofMinutes(15);

    private static final Duration VERIFY_RATE_LIMIT_LOCK =
            Duration.ofMinutes(15);

    private static final Duration RESEND_RATE_LIMIT_WINDOW =
            Duration.ofHours(1);

    private static final Duration RESEND_RATE_LIMIT_LOCK =
            Duration.ofHours(1);

    private static final String VERIFY_RATE_LIMIT_PREFIX =
            "AUTH_RATE_LIMIT:v1:VERIFY_OTP_ACCOUNT:";

    private static final String RESEND_RATE_LIMIT_PREFIX =
            "AUTH_RATE_LIMIT:v1:RESEND_OTP_ACCOUNT:";

    private static final String HMAC_ALGORITHM = "HmacSHA256";

    private final EmailVerificationTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final EmailOutboxService emailOutboxService;
    private final EmailService emailService;
    private final AuthRateLimitService authRateLimitService;

    private final SecureRandom secureRandom = new SecureRandom();

    @Value("${app.security.email-otp-hmac-secret}")
    private String otpHmacSecret;

    public EmailVerificationTokenService(
            EmailVerificationTokenRepository tokenRepository,
            UserRepository userRepository,
            EmailOutboxService emailOutboxService,
            EmailService emailService,
            AuthRateLimitService authRateLimitService
    ) {
        this.tokenRepository = tokenRepository;
        this.userRepository = userRepository;
        this.emailOutboxService = emailOutboxService;
        this.emailService = emailService;
        this.authRateLimitService = authRateLimitService;
    }

    // =========================================================
    // CREATE VERIFICATION OTP
    // =========================================================

    @Transactional
    public void createVerificationOtp(User user) {

        if (user == null || user.getId() == null) {
            throw new IllegalArgumentException(
                    "A persisted user is required to create an OTP."
            );
        }

        if (user.getEmail() == null || user.getEmail().isBlank()) {
            throw new IllegalArgumentException(
                    "User email is required to create an OTP."
            );
        }

        validateHmacSecret();

        LocalDateTime now = LocalDateTime.now();

        // Find the latest OTP for this user.

        tokenRepository
                .findTopByUserIdOrderByCreatedAtDesc(user.getId())
                .ifPresent(previous -> {

                    if (previous.getCreatedAt() == null) {
                        throw new IllegalStateException(
                                "Previous OTP creation time is missing."
                        );
                    }

                    LocalDateTime nextAllowedTime =
                            previous.getCreatedAt().plusSeconds(
                                    RESEND_COOLDOWN_SECONDS
                            );

                    if (nextAllowedTime.isAfter(now)) {
                        throw new ResponseStatusException(
                                HttpStatus.TOO_MANY_REQUESTS,
                                "Please wait before requesting another OTP."
                        );
                    }

                    // Invalidate previous OTP.

                    if (previous.getUsedAt() == null) {
                        previous.setUsedAt(now);
                        tokenRepository.save(previous);
                    }
                });

        // Generate a cryptographically secure six-digit OTP.

        String otp = generateOtp();

        EmailVerificationToken token =
                new EmailVerificationToken();

        token.setUser(user);

        token.setTokenHash(hashOtp(otp));

        token.setExpiresAt(
                now.plusMinutes(OTP_EXPIRY_MINUTES)
        );

        token.setAttemptCount(0);

        tokenRepository.save(token);

        // Queue encrypted email.

        String emailContent =
                emailService.buildEmailVerificationOtpContent(
                        user.getName(),
                        otp
                );

        emailOutboxService.enqueueEmail(
                "EMAIL_VERIFICATION_OTP",
                user.getEmail(),
                "Verify Your Electronics Platform Account",
                emailContent
        );
    }

    // =========================================================
    // VERIFY EMAIL
    // =========================================================

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public void verifyEmail(String email, String otp) {

        String normalizedEmail = normalizeEmail(email);

        validateOtpFormat(otp);

        validateHmacSecret();

        // Account-level rate limiting.

        String rateLimitIdentifier =
                VERIFY_RATE_LIMIT_PREFIX + normalizedEmail;

        boolean allowed = authRateLimitService.allowRequest(
                rateLimitIdentifier,
                VERIFY_RATE_LIMIT_MAX_ATTEMPTS,
                VERIFY_RATE_LIMIT_WINDOW,
                VERIFY_RATE_LIMIT_LOCK
        );

        if (!allowed) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Too many verification attempts. Please try again later."
            );
        }

        // Lock user to prevent concurrent verification/resend.

        User user = userRepository
                .findByEmailForUpdate(normalizedEmail)
                .orElseThrow(this::invalidOtpException);

        // Already activated account: idempotent response.

        if (user.getAccountStatus() == AccountStatus.ACTIVE) {

            clearRateLimitAfterCommit(rateLimitIdentifier);

            return;
        }

        if (user.getAccountStatus()
                != AccountStatus.PENDING_VERIFICATION) {

            throw invalidOtpException();
        }

        // Retrieve latest OTP.

        EmailVerificationToken token = tokenRepository
                .findTopByUserIdOrderByCreatedAtDesc(user.getId())
                .orElseThrow(this::invalidOtpException);

        LocalDateTime now = LocalDateTime.now();

        // Validate OTP lifecycle.

        if (token.getUsedAt() != null
                || token.getExpiresAt() == null
                || !token.getExpiresAt().isAfter(now)
                || token.getAttemptCount() >= MAX_ATTEMPTS) {

            throw invalidOtpException();
        }

        // Increment attempt before comparing.

        token.setAttemptCount(
                token.getAttemptCount() + 1
        );

        String suppliedHash = hashOtp(otp);

        String storedHash = token.getTokenHash();

        if (storedHash == null) {
            throw new IllegalStateException(
                    "Stored OTP hash is missing."
            );
        }

        boolean matches = MessageDigest.isEqual(
                storedHash.getBytes(StandardCharsets.US_ASCII),
                suppliedHash.getBytes(StandardCharsets.US_ASCII)
        );

        if (!matches) {

            // noRollbackFor ensures this failed attempt is persisted.

            tokenRepository.save(token);

            throw invalidOtpException();
        }

        // OTP successfully verified.

        token.setUsedAt(now);

        tokenRepository.save(token);

        // Activate account.

        user.setAccountStatus(AccountStatus.ACTIVE);

        user.setEmailVerifiedAt(now);

        userRepository.save(user);

        // Clear rate limit only after transaction commits.

        clearRateLimitAfterCommit(rateLimitIdentifier);
    }

    // =========================================================
    // RESEND VERIFICATION OTP
    // =========================================================

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public void resendVerificationOtp(String email) {

        String normalizedEmail = normalizeEmail(email);

        String rateLimitIdentifier =
                RESEND_RATE_LIMIT_PREFIX + normalizedEmail;

        // Apply rate limiting before account lookup.

        boolean allowed = authRateLimitService.allowRequest(
                rateLimitIdentifier,
                RESEND_RATE_LIMIT_MAX_ATTEMPTS,
                RESEND_RATE_LIMIT_WINDOW,
                RESEND_RATE_LIMIT_LOCK
        );

        if (!allowed) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Too many OTP requests. Please try again later."
            );
        }

        User user = userRepository
                .findByEmailForUpdate(normalizedEmail)
                .orElse(null);

        // Generic response prevents account enumeration.

        if (user == null
                || user.getAccountStatus()
                != AccountStatus.PENDING_VERIFICATION) {

            return;
        }

        // createVerificationOtp participates in this transaction.
        // Cooldown rejection is intentionally handled here.

        try {

            createVerificationOtp(user);

        } catch (ResponseStatusException exception) {

            if (exception.getStatusCode()
                    != HttpStatus.TOO_MANY_REQUESTS) {

                throw exception;
            }
        }
    }

    // =========================================================
    // OTP GENERATION
    // =========================================================

    private String generateOtp() {

        return String.format(
                Locale.ROOT,
                "%06d",
                secureRandom.nextInt(1_000_000)
        );
    }

    // =========================================================
    // OTP FORMAT VALIDATION
    // =========================================================

    private void validateOtpFormat(String otp) {

        if (otp == null || !otp.matches("^[0-9]{6}$")) {
            throw invalidOtpException();
        }
    }

    // =========================================================
    // HMAC SECRET VALIDATION
    // =========================================================

    private void validateHmacSecret() {

        if (otpHmacSecret == null
                || otpHmacSecret.getBytes(StandardCharsets.UTF_8).length < 32) {

            throw new IllegalStateException(
                    "EMAIL_OTP_HMAC_SECRET must contain at least 32 bytes."
            );
        }
    }

    // =========================================================
    // OTP HMAC HASHING
    // =========================================================

    private String hashOtp(String otp) {

        validateHmacSecret();

        try {

            Mac mac = Mac.getInstance(HMAC_ALGORITHM);

            SecretKeySpec key = new SecretKeySpec(
                    otpHmacSecret.getBytes(StandardCharsets.UTF_8),
                    HMAC_ALGORITHM
            );

            mac.init(key);

            byte[] hash = mac.doFinal(
                    otp.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (Exception exception) {

            throw new IllegalStateException(
                    "Unable to securely hash email verification OTP.",
                    exception
            );
        }
    }

    // =========================================================
    // EMAIL NORMALIZATION
    // =========================================================

    private String normalizeEmail(String email) {

        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A valid email address is required."
            );
        }

        return email.trim().toLowerCase(Locale.ROOT);
    }

    // =========================================================
    // CLEAR RATE LIMIT AFTER COMMIT
    // =========================================================

    private void clearRateLimitAfterCommit(String identifier) {

        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException(
                    "Transaction synchronization is not active."
            );
        }

        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    public void afterCommit() {

                        try {

                            authRateLimitService.clearAttempts(
                                    identifier
                            );

                        } catch (RuntimeException exception) {

                            // Cleanup failure must not undo successful
                            // email verification.

                            org.slf4j.LoggerFactory
                                    .getLogger(EmailVerificationTokenService.class)
                                    .error(
                                            "Failed to clear OTP rate limit.",
                                            exception
                                    );
                        }
                    }
                }
        );
    }

    // =========================================================
    // INVALID OTP RESPONSE
    // =========================================================

    private ResponseStatusException invalidOtpException() {

        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Invalid or expired verification code."
        );
    }
}