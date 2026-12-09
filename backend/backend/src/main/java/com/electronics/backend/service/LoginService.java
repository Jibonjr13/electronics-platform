package com.electronics.backend.service;

import com.electronics.backend.config.JwtProperties;
import com.electronics.backend.dto.LoginRequest;
import com.electronics.backend.dto.LoginResponse;
import com.electronics.backend.entity.User;
import com.electronics.backend.entity.UserSession;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.exception.EmailVerificationRequiredException;
import com.electronics.backend.exception.SecondFactorRequiredException;
import com.electronics.backend.repository.UserRepository;
import com.electronics.backend.repository.UserSessionRepository;
import com.electronics.backend.security.JwtService;
import com.electronics.backend.security.TokenGenerator;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class LoginService {

    private static final Logger log =
            LoggerFactory.getLogger(LoginService.class);

    private static final int MAX_FAILED_ATTEMPTS = 5;

    private static final long LOCK_DURATION_MINUTES = 15;

    private static final int RATE_LIMIT_MAX_ATTEMPTS = 5;

    private static final Duration RATE_LIMIT_WINDOW =
            Duration.ofMinutes(15);

    private static final Duration RATE_LIMIT_LOCK =
            Duration.ofMinutes(15);

    private static final int BCRYPT_MAX_PASSWORD_BYTES = 72;

    private static final String RATE_LIMIT_PREFIX =
            "AUTH_RATE_LIMIT:v1:LOGIN_ACCOUNT:";

    private final UserRepository userRepository;
    private final UserSessionRepository userSessionRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TokenGenerator tokenGenerator;
    private final JwtProperties jwtProperties;
    private final AuthRateLimitService authRateLimitService;
    private final AccountManagementService accountManagementService;
    private final SessionMetadataService sessionMetadataService;
    private final AppNotificationService appNotificationService;

    public LoginService(
            UserRepository userRepository,
            UserSessionRepository userSessionRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            TokenGenerator tokenGenerator,
            JwtProperties jwtProperties,
            AuthRateLimitService authRateLimitService,
            AccountManagementService accountManagementService,
            SessionMetadataService sessionMetadataService,
            AppNotificationService appNotificationService
    ) {
        this.userRepository = userRepository;
        this.userSessionRepository = userSessionRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.tokenGenerator = tokenGenerator;
        this.jwtProperties = jwtProperties;
        this.authRateLimitService = authRateLimitService;
        this.accountManagementService = accountManagementService;
        this.sessionMetadataService = sessionMetadataService;
        this.appNotificationService = appNotificationService;
    }

    @Transactional(
            noRollbackFor = {
                    BadCredentialsException.class,
                    SecondFactorRequiredException.class
            }
    )
    public LoginResponse login(LoginRequest request) {

        // 1. Validate and normalize email.

        if (request == null
                || request.email() == null
                || request.email().isBlank()
                || request.password() == null
                || request.password().isEmpty()) {

            throw new BadCredentialsException(
                    "Invalid email or password"
            );
        }

        String email = request.email()
                .trim()
                .toLowerCase(Locale.ROOT);

        String password = request.password();

        // 2. Apply account-level rate limiting.

        String rateLimitIdentifier =
                RATE_LIMIT_PREFIX + email;

        boolean allowed = authRateLimitService.allowRequest(
                rateLimitIdentifier,
                RATE_LIMIT_MAX_ATTEMPTS,
                RATE_LIMIT_WINDOW,
                RATE_LIMIT_LOCK
        );

        if (!allowed) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Too many login attempts. Please try again later."
            );
        }

        // 3. Find and lock user.

        User user = userRepository.findByEmailForUpdate(email)
                .orElseThrow(() ->
                        new BadCredentialsException(
                                "Invalid email or password"
                        )
                );

        LocalDateTime now = LocalDateTime.now();

        // 4. Check account lock.

        if (user.getLockedUntil() != null) {

            if (user.getLockedUntil().isAfter(now)) {
                throw new BadCredentialsException(
                        "Invalid email or password"
                );
            }

            // Previous lock has expired.

            user.setLockedUntil(null);
            user.setFailedLoginAttempts(0);
        }

        // 5. Validate BCrypt password length.

        int passwordBytes = password.getBytes(
                StandardCharsets.UTF_8
        ).length;

        if (passwordBytes > BCRYPT_MAX_PASSWORD_BYTES) {
            throw new BadCredentialsException(
                    "Invalid email or password"
            );
        }

        // 6. Verify password.

        if (!passwordEncoder.matches(
                password,
                user.getPasswordHash()
        )) {

            int attempts = user.getFailedLoginAttempts() == null
                    ? 0
                    : user.getFailedLoginAttempts();

            attempts++;

            user.setFailedLoginAttempts(attempts);

            if (attempts >= MAX_FAILED_ATTEMPTS) {

                user.setLockedUntil(
                        now.plusMinutes(LOCK_DURATION_MINUTES)
                );
            }

            throw new BadCredentialsException(
                    "Invalid email or password"
            );
        }

        // 7. Check account status.

        if (user.getAccountStatus() == AccountStatus.PENDING_VERIFICATION) {
            throw new EmailVerificationRequiredException(
                    "Your email address is not verified. Please verify your email before signing in."
            );
        }

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new DisabledException(
                    "Account is not active"
            );
        }

        if (user.isTotpEnabled()) {
            if (request.totpCode() == null || request.totpCode().isBlank()) {
                throw new SecondFactorRequiredException("Authenticator code is required.");
            }
            if (!accountManagementService.verifyLoginTotp(user, request.totpCode())) {
                throw new BadCredentialsException("Invalid email, password or authenticator code");
            }
        } else if (user.isEmailOtpEnabled() || user.isSmsOtpEnabled()) {
            String method = request.secondFactorMethod();
            if (method == null || method.isBlank()) method = user.isEmailOtpEnabled() ? "EMAIL" : "SMS";
            method = method.toUpperCase(Locale.ROOT);
            if (("EMAIL".equals(method) && !user.isEmailOtpEnabled()) || ("SMS".equals(method) && !user.isSmsOtpEnabled())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected sign-in verification method is not enabled");
            }
            if (request.secondFactorCode() == null || request.secondFactorCode().isBlank()) {
                accountManagementService.requestLoginOtp(user, method);
                throw new SecondFactorRequiredException("A sign-in verification code has been sent to your " + method.toLowerCase(Locale.ROOT));
            }
            if (!accountManagementService.verifyLoginOtp(user, method, request.secondFactorCode())) {
                throw new BadCredentialsException("Invalid email, password or verification code");
            }
        }

        // 8. Reset failed login attempts.

        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);

        // Clear account-level rate limit only after commit.

        clearRateLimitAfterCommit(rateLimitIdentifier);

        // 9. Collect database roles.

        Set<String> roles = user.getRoles()
                .stream()
                .map(role -> role.getName())
                .collect(Collectors.toSet());

        // 10. Validate session expiration configuration.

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

        // 11. Generate refresh token.

        String refreshToken = tokenGenerator.generateToken();

        // 12. Create user session.

        UserSession userSession = new UserSession();

        userSession.setUser(user);

        userSession.setRefreshTokenHash(
                tokenGenerator.hashToken(refreshToken)
        );

        userSession.setFamilyId(
                UUID.randomUUID().toString()
        );

        userSession.setExpiresAt(
                now.plusSeconds(idleExpiration)
        );

        userSession.setAbsoluteExpiresAt(
                now.plusSeconds(absoluteExpiration)
        );

        userSession.setLastUsedAt(now);
        sessionMetadataService.capture(userSession);

        // 13. Save session.

        UserSession savedSession =
                userSessionRepository.saveAndFlush(userSession);
        appNotificationService.create(user.getId(), null, "LOGIN_SECURITY", "New sign-in to your account",
                "A new sign-in was detected from " + (savedSession.getDeviceLabel() == null ? "a device" : savedSession.getDeviceLabel()) + ".",
                "/account", "login-security:" + savedSession.getId());

        // 14. Generate access token.

        String accessToken = jwtService.generateAccessToken(
                user.getEmail(),
                roles,
                savedSession.getId(),
                user.getTokenVersion()
        );

        // 15. Return authentication response.

        return new LoginResponse(
                accessToken,
                refreshToken,
                "Bearer",
                jwtProperties.getAccessTokenExpiration()
        );
    }

    private void clearRateLimitAfterCommit(String identifier) {

        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException(
                    "Transaction synchronization is not active"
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

                            // A rate-limit cleanup failure must not
                            // invalidate an already successful login.

                            log.error(
                                    "Failed to clear login rate limit",
                                    exception
                            );
                        }
                    }
                }
        );
    }
}