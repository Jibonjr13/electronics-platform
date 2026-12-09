package com.electronics.backend.service;

import com.electronics.backend.config.GoogleAuthProperties;
import com.electronics.backend.config.JwtProperties;

import com.electronics.backend.dto.GoogleAuthStatusResponse;
import com.electronics.backend.dto.LoginResponse;

import com.electronics.backend.entity.Role;
import com.electronics.backend.entity.User;
import com.electronics.backend.entity.UserAuthProvider;
import com.electronics.backend.entity.UserSession;

import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.exception.SecondFactorRequiredException;

import com.electronics.backend.repository.RoleRepository;
import com.electronics.backend.repository.UserAuthProviderRepository;
import com.electronics.backend.repository.UserRepository;
import com.electronics.backend.repository.UserSessionRepository;

import com.electronics.backend.security.JwtService;
import com.electronics.backend.security.TokenGenerator;

import org.springframework.beans.factory.annotation.Qualifier;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class GoogleAuthService {

    private static final String PROVIDER = "GOOGLE";
    private static final String CUSTOMER_ROLE = "CUSTOMER";

    private static final int GOOGLE_LOGIN_MAX_ATTEMPTS = 10;

    private static final Duration GOOGLE_LOGIN_WINDOW =
            Duration.ofMinutes(15);

    private static final Duration GOOGLE_LOGIN_LOCK_DURATION =
            Duration.ofMinutes(15);

    private static final int MAX_BCRYPT_PASSWORD_BYTES = 72;

    private static final String GOOGLE_LOGIN_RATE_LIMIT_PREFIX =
            "AUTH_RATE_LIMIT:v1:GOOGLE_LOGIN_ACCOUNT:";

    private final JwtDecoder googleJwtDecoder;
    private final GoogleAuthProperties googleAuthProperties;
    private final JwtProperties jwtProperties;

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final UserAuthProviderRepository authProviderRepository;
    private final UserSessionRepository userSessionRepository;

    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TokenGenerator tokenGenerator;
    private final SessionMetadataService sessionMetadataService;
    private final AccountManagementService accountManagementService;
    private final AppNotificationService appNotificationService;
    private final AuthRateLimitService authRateLimitService;

    public GoogleAuthService(
            @Qualifier("googleJwtDecoder")
            JwtDecoder googleJwtDecoder,
            GoogleAuthProperties googleAuthProperties,
            JwtProperties jwtProperties,
            UserRepository userRepository,
            RoleRepository roleRepository,
            UserAuthProviderRepository authProviderRepository,
            UserSessionRepository userSessionRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService,
            TokenGenerator tokenGenerator,
            SessionMetadataService sessionMetadataService,
            AccountManagementService accountManagementService,
            AppNotificationService appNotificationService,
            AuthRateLimitService authRateLimitService
    ) {

        this.googleJwtDecoder = googleJwtDecoder;
        this.googleAuthProperties = googleAuthProperties;
        this.jwtProperties = jwtProperties;

        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.authProviderRepository = authProviderRepository;
        this.userSessionRepository = userSessionRepository;

        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.tokenGenerator = tokenGenerator;
        this.sessionMetadataService = sessionMetadataService;
        this.accountManagementService = accountManagementService;
        this.appNotificationService = appNotificationService;
        this.authRateLimitService = authRateLimitService;
    }

    // =========================================================
    // GOOGLE LOGIN
    // =========================================================

    @Transactional(noRollbackFor = SecondFactorRequiredException.class)
    public LoginResponse authenticate(String rawIdToken) {
        return authenticate(rawIdToken, null, null, null);
    }

    @Transactional(noRollbackFor = SecondFactorRequiredException.class)
    public LoginResponse authenticate(String rawIdToken, String totpCode) {
        return authenticate(rawIdToken, totpCode, null, null);
    }

    @Transactional(noRollbackFor = SecondFactorRequiredException.class)
    public LoginResponse authenticate(String rawIdToken, String totpCode, String secondFactorMethod, String secondFactorCode) {

        ensureGoogleAuthenticationEnabled();

        Jwt googleToken = verifyGoogleToken(rawIdToken);

        String subject = googleToken.getSubject();

        String email = normalizeEmail(
                googleToken.getClaimAsString("email")
        );

        String name = googleToken.getClaimAsString("name");

        if (subject == null || subject.isBlank() || email == null) {
            throw invalidGoogleToken();
        }

        String rateLimitIdentifier =
                GOOGLE_LOGIN_RATE_LIMIT_PREFIX + email;

        boolean allowed = authRateLimitService.allowRequest(
                rateLimitIdentifier,
                GOOGLE_LOGIN_MAX_ATTEMPTS,
                GOOGLE_LOGIN_WINDOW,
                GOOGLE_LOGIN_LOCK_DURATION
        );

        if (!allowed) {
            throw new ResponseStatusException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Too many Google login attempts. Please try again later."
            );
        }

        var existingProvider =
                authProviderRepository
                        .findByProviderAndProviderSubjectForUpdate(
                                PROVIDER,
                                subject
                        );

        User user;

        if (existingProvider.isPresent()) {

            UserAuthProvider provider = existingProvider.get();

            user = userRepository.findByIdForUpdate(
                    provider.getUser().getId()
            ).orElseThrow(
                    GoogleAuthService::invalidGoogleToken
            );

        } else {

            user = createOrRejectNewGoogleAccount(
                    subject,
                    email,
                    name
            );
        }

        ensureAccountActive(user);
        if (user.isTotpEnabled()) {
            if (totpCode == null || totpCode.isBlank()) throw new SecondFactorRequiredException("Authenticator code is required.");
            if (!accountManagementService.verifyLoginTotp(user, totpCode)) throw new BadCredentialsException("Invalid Google credentials or authenticator code");
        } else if (user.isEmailOtpEnabled() || user.isSmsOtpEnabled()) {
            String method = secondFactorMethod == null || secondFactorMethod.isBlank() ? (user.isEmailOtpEnabled() ? "EMAIL" : "SMS") : secondFactorMethod.toUpperCase(Locale.ROOT);
            if (("EMAIL".equals(method) && !user.isEmailOtpEnabled()) || ("SMS".equals(method) && !user.isSmsOtpEnabled())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected sign-in verification method is not enabled");
            if (secondFactorCode == null || secondFactorCode.isBlank()) {
                accountManagementService.requestLoginOtp(user, method);
                throw new SecondFactorRequiredException("A sign-in verification code has been sent to your " + method.toLowerCase(Locale.ROOT));
            }
            if (!accountManagementService.verifyLoginOtp(user, method, secondFactorCode)) throw new BadCredentialsException("Invalid Google credentials or verification code");
        }

        LoginResponse response = createSession(user);

        clearRateLimitAfterCommit(rateLimitIdentifier);

        return response;
    }

    // =========================================================
    // GOOGLE ACCOUNT LINKING
    // =========================================================

    @Transactional
    public void linkGoogleAccount(
            String authenticatedEmail,
            String rawIdToken,
            String currentPassword
    ) {

        ensureGoogleAuthenticationEnabled();

        String accountEmail = normalizeEmail(authenticatedEmail);

        if (accountEmail == null) {
            throw new BadCredentialsException(
                    "Authentication is required"
            );
        }

        User user = userRepository.findByEmailForUpdate(accountEmail)
                .orElseThrow(
                        () -> new BadCredentialsException(
                                "Account is not available"
                        )
                );

        ensureAccountActive(user);

        validateCurrentPassword(currentPassword);

        if (user.getPasswordHash() == null
                || !passwordEncoder.matches(
                        currentPassword,
                        user.getPasswordHash()
                )) {

            throw new BadCredentialsException(
                    "Current password is incorrect"
            );
        }

        Jwt googleToken = verifyGoogleToken(rawIdToken);

        String subject = googleToken.getSubject();

        String googleEmail = normalizeEmail(
                googleToken.getClaimAsString("email")
        );

        if (subject == null
                || subject.isBlank()
                || googleEmail == null
                || !accountEmail.equals(googleEmail)) {

            throw new BadCredentialsException(
                    "Google account email must match your platform account email"
            );
        }

        var existingGoogleIdentity =
                authProviderRepository
                        .findByProviderAndProviderSubjectForUpdate(
                                PROVIDER,
                                subject
                        );

        if (existingGoogleIdentity.isPresent()) {

            UserAuthProvider existingProvider =
                    existingGoogleIdentity.get();

            if (!existingProvider.getUser().getId()
                    .equals(user.getId())) {

                throw googleLinkConflict();
            }

            existingProvider.setProviderEmail(googleEmail);

            return;
        }

        var existingUserProvider =
                authProviderRepository
                        .findByUserIdAndProviderForUpdate(
                                user.getId(),
                                PROVIDER
                        );

        if (existingUserProvider.isPresent()) {
            throw googleLinkConflict();
        }

        UserAuthProvider provider = new UserAuthProvider();

        provider.setUser(user);
        provider.setProvider(PROVIDER);
        provider.setProviderSubject(subject);
        provider.setProviderEmail(googleEmail);

        try {

            authProviderRepository.saveAndFlush(provider);

        } catch (DataIntegrityViolationException exception) {

            throw googleLinkConflict();
        }
    }

    // =========================================================
    // CURRENT PASSWORD VALIDATION
    // =========================================================

    private void validateCurrentPassword(String currentPassword) {

        if (currentPassword == null
                || currentPassword.isBlank()
                || currentPassword.getBytes(StandardCharsets.UTF_8).length
                        > MAX_BCRYPT_PASSWORD_BYTES) {

            throw new BadCredentialsException(
                    "Current password is incorrect"
            );
        }
    }

    // =========================================================
    // GOOGLE ACCOUNT STATUS
    // =========================================================

    @Transactional(readOnly = true)
    public GoogleAuthStatusResponse getGoogleLinkStatus(
            String authenticatedEmail
    ) {

        String email = normalizeEmail(authenticatedEmail);

        if (email == null) {
            throw new BadCredentialsException(
                    "Authentication is required"
            );
        }

        User user = userRepository.findByEmail(email)
                .orElseThrow(
                        () -> new BadCredentialsException(
                                "Account is not available"
                        )
                );

        ensureAccountActive(user);

        var provider = authProviderRepository
                .findByUser_IdAndProvider(
                        user.getId(),
                        PROVIDER
                );

        if (provider.isEmpty()) {

            return new GoogleAuthStatusResponse(
                    false,
                    null,
                    null
            );
        }

        UserAuthProvider linkedProvider = provider.get();

        return new GoogleAuthStatusResponse(
                true,
                linkedProvider.getProviderEmail(),
                linkedProvider.getLinkedAt()
        );
    }

    // =========================================================
    // NEW GOOGLE ACCOUNT
    // =========================================================

    private User createOrRejectNewGoogleAccount(
            String subject,
            String email,
            String googleName
    ) {

        User existingUser = userRepository.findByEmailForUpdate(email)
                .orElse(null);

        if (existingUser != null) {

            throw new BadCredentialsException(
                    "Unable to sign in with Google. Sign in using your existing account, then link Google from account settings."
            );
        }

        User newUser = createCustomerAccount(
                email,
                googleName
        );

        UserAuthProvider provider = new UserAuthProvider();

        provider.setUser(newUser);
        provider.setProvider(PROVIDER);
        provider.setProviderSubject(subject);
        provider.setProviderEmail(email);

        try {

            authProviderRepository.saveAndFlush(provider);

        } catch (DataIntegrityViolationException exception) {

            throw googleLinkConflict();
        }

        return newUser;
    }

    // =========================================================
    // CREATE CUSTOMER ACCOUNT
    // =========================================================

    private User createCustomerAccount(
            String email,
            String googleName
    ) {

        Role customerRole = roleRepository.findByNameForUpdate(
                CUSTOMER_ROLE
        ).orElseThrow(
                () -> new IllegalStateException(
                        "CUSTOMER role is not configured"
                )
        );

        User user = new User();

        user.setName(
                googleName == null || googleName.isBlank()
                        ? email.substring(0, email.indexOf('@'))
                        : googleName.trim()
        );

        user.setEmail(email);
        user.setUsername("user-" + java.util.UUID.randomUUID().toString().substring(0, 12));

        user.setPasswordHash(
                passwordEncoder.encode(
                        tokenGenerator.generateToken()
                )
        );
        user.setLocalPasswordSet(false);

        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(LocalDateTime.now());

        user.setFailedLoginAttempts(0);
        user.setTokenVersion(0);

        user.setRoles(
                new HashSet<>(Set.of(customerRole))
        );

        try {

            return userRepository.saveAndFlush(user);

        } catch (DataIntegrityViolationException exception) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "An account with this email already exists"
            );
        }
    }

    // =========================================================
    // GOOGLE TOKEN VERIFICATION
    // =========================================================

    private Jwt verifyGoogleToken(String rawIdToken) {

        if (rawIdToken == null
                || rawIdToken.isBlank()
                || rawIdToken.length() > 10000) {

            throw invalidGoogleToken();
        }

        try {

            // Signature, expiry, issuer and audience are validated
            // by the dedicated Google JwtDecoder configuration.
            Jwt jwt = googleJwtDecoder.decode(rawIdToken);

            Boolean emailVerified =
                    jwt.getClaimAsBoolean("email_verified");

            String subject = jwt.getSubject();

            String email = jwt.getClaimAsString("email");

            if (!Boolean.TRUE.equals(emailVerified)
                    || subject == null
                    || subject.isBlank()
                    || email == null
                    || email.isBlank()) {

                throw invalidGoogleToken();
            }

            return jwt;

        } catch (JwtException exception) {

            throw invalidGoogleToken();
        }
    }

    // =========================================================
    // GOOGLE CONFIGURATION
    // =========================================================

    private void ensureGoogleAuthenticationEnabled() {

        if (!googleAuthProperties.isEnabled()) {

            throw new BadCredentialsException(
                    "Google authentication is unavailable"
            );
        }

        String clientId = googleAuthProperties.getClientId();

        if (clientId == null || clientId.isBlank()) {

            throw new IllegalStateException(
                    "Google Client ID is not configured"
            );
        }
    }

    // =========================================================
    // ACCOUNT VALIDATION
    // =========================================================

    private void ensureAccountActive(User user) {

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {

            throw new BadCredentialsException(
                    "Account is not available"
            );
        }
    }

    // =========================================================
    // CREATE PLATFORM SESSION
    // =========================================================

    private LoginResponse createSession(User user) {

        LocalDateTime now = LocalDateTime.now();

        long idleExpiration =
                jwtProperties.getIdleSessionExpiration();

        long absoluteExpiration =
                jwtProperties.getAbsoluteSessionExpiration();

        if (idleExpiration <= 0
                || absoluteExpiration <= 0
                || idleExpiration > absoluteExpiration) {

            throw new IllegalStateException(
                    "Invalid session expiration configuration"
            );
        }

        Set<String> roles = user.getRoles()
                .stream()
                .map(Role::getName)
                .collect(Collectors.toSet());

        String refreshToken = tokenGenerator.generateToken();

        UserSession session = new UserSession();

        session.setUser(user);

        session.setRefreshTokenHash(
                tokenGenerator.hashToken(refreshToken)
        );

        session.setFamilyId(
                UUID.randomUUID().toString()
        );

        session.setExpiresAt(
                now.plusSeconds(idleExpiration)
        );

        session.setAbsoluteExpiresAt(
                now.plusSeconds(absoluteExpiration)
        );

        session.setLastUsedAt(now);
        sessionMetadataService.capture(session);

        UserSession savedSession =
                userSessionRepository.saveAndFlush(session);
        appNotificationService.create(user.getId(), null, "LOGIN_SECURITY", "New Google sign-in to your account",
                "A new Google sign-in was detected from " + (savedSession.getDeviceLabel() == null ? "a device" : savedSession.getDeviceLabel()) + ".",
                "/account", "google-login-security:" + savedSession.getId());

        String accessToken = jwtService.generateAccessToken(
                user.getEmail(),
                roles,
                savedSession.getId(),
                user.getTokenVersion()
        );

        return new LoginResponse(
                accessToken,
                refreshToken,
                "Bearer",
                jwtProperties.getAccessTokenExpiration()
        );
    }

    // =========================================================
    // CLEAR RATE LIMIT AFTER TRANSACTION COMMIT
    // =========================================================

    private void clearRateLimitAfterCommit(String identifier) {

        if (!TransactionSynchronizationManager
                .isSynchronizationActive()) {

            throw new IllegalStateException(
                    "Transaction synchronization is not active"
            );
        }

        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {

                    @Override
                    public void afterCommit() {

                        authRateLimitService.clearAttempts(identifier);
                    }
                }
        );
    }

    // =========================================================
    // ERROR HANDLING
    // =========================================================

    private ResponseStatusException googleLinkConflict() {

        return new ResponseStatusException(
                HttpStatus.CONFLICT,
                "This Google account is already linked or cannot be linked to this account"
        );
    }

    private static BadCredentialsException invalidGoogleToken() {

        return new BadCredentialsException(
                "Invalid Google authentication"
        );
    }

    // =========================================================
    // EMAIL NORMALIZATION
    // =========================================================

    private static String normalizeEmail(String email) {

        if (email == null || email.isBlank()) {
            return null;
        }

        return email.trim().toLowerCase(Locale.ROOT);
    }
}