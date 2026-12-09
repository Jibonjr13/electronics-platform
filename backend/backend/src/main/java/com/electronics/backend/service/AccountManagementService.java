package com.electronics.backend.service;

import com.electronics.backend.entity.*;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.repository.*;
import com.electronics.backend.security.EmailPayloadEncryptionService;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;

@Service
public class AccountManagementService {
    private final UserRepository users;
    private final UserSessionRepository sessions;
    private final UserAuthProviderRepository providers;
    private final EmailChangeTokenRepository emailTokens;
    private final EmailOutboxService outbox;
    private final EmailOutboxRepository emailOutboxRepository;
    private final EmailPayloadEncryptionService encryption;
    private final PasswordEncoder passwordEncoder;
    private final AuthRateLimitService rateLimitService;
    private final AccountDeletionRequestRepository deletionRequests;
    private final AddressRepository addresses;
    private final AppNotificationService appNotificationService;
    private final AppNotificationRepository appNotifications;
    private final NotificationPreferenceRepository notificationPreferences;
    private final AccountOtpChallengeRepository otpChallenges;
    private final SmsDeliveryService smsDelivery;
    private final WebAuthnCredentialRepository webAuthnCredentials;
    private final WebAuthnChallengeRepository webAuthnChallenges;
    @Value("${app.security.email-otp-hmac-secret}")
    private String otpHmacSecret;
    private final SecureRandom random = new SecureRandom();

    public AccountManagementService(UserRepository users, UserSessionRepository sessions,
            UserAuthProviderRepository providers, EmailChangeTokenRepository emailTokens,
            EmailOutboxService outbox, EmailOutboxRepository emailOutboxRepository, EmailPayloadEncryptionService encryption, PasswordEncoder passwordEncoder,
            AuthRateLimitService rateLimitService, AccountDeletionRequestRepository deletionRequests, AddressRepository addresses,
            AppNotificationService appNotificationService, AppNotificationRepository appNotifications,
            NotificationPreferenceRepository notificationPreferences,
            AccountOtpChallengeRepository otpChallenges, SmsDeliveryService smsDelivery,
            WebAuthnCredentialRepository webAuthnCredentials, WebAuthnChallengeRepository webAuthnChallenges) {
        this.users = users; this.sessions = sessions; this.providers = providers; this.emailTokens = emailTokens;
        this.outbox = outbox; this.emailOutboxRepository = emailOutboxRepository; this.encryption = encryption; this.passwordEncoder = passwordEncoder; this.rateLimitService = rateLimitService;
        this.deletionRequests = deletionRequests;
        this.addresses = addresses;
        this.appNotificationService = appNotificationService;
        this.appNotifications = appNotifications;
        this.notificationPreferences = notificationPreferences;
        this.otpChallenges = otpChallenges;
        this.smsDelivery = smsDelivery;
        this.webAuthnCredentials = webAuthnCredentials;
        this.webAuthnChallenges = webAuthnChallenges;
    }

    @Transactional(readOnly=true)
    public List<SessionView> sessions(Long userId, Long currentSessionId) {
        return sessions.findActiveSessions(userId, LocalDateTime.now()).stream()
                .map(s -> new SessionView(s.getId(), s.getDeviceLabel(), s.getUserAgent(), s.getIpAddress(),
                        s.getCreatedAt(), s.getLastUsedAt(), s.getExpiresAt(), Objects.equals(s.getId(), currentSessionId)))
                .toList();
    }

    @Transactional
    public void revokeSession(Long userId, Long sessionId, Long currentSessionId) {
        if (Objects.equals(sessionId, currentSessionId)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use sign out to revoke the current session");
        UserSession s = sessions.findByIdAndUserId(sessionId, userId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        if (s.getRevokedAt() == null) { s.setRevokedAt(LocalDateTime.now()); sessions.save(s); }
    }

    @Transactional
    public int revokeOtherSessions(Long userId, Long currentSessionId) {
        return sessions.revokeOtherSessions(userId, currentSessionId, LocalDateTime.now());
    }

    @Transactional
    public void updateProfile(Long userId, String name, String phone, String username, String avatarUrl) {
        User u = userForUpdate(userId);
        if (name == null || name.isBlank() || name.trim().length() > 100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name must be between 1 and 100 characters");
        if (phone != null && !phone.isBlank() && !phone.trim().matches("[+0-9() .-]{7,20}"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a valid phone number");
        u.setName(name.trim());
        String nextPhone = phone == null || phone.isBlank() ? null : phone.trim();
        if (!Objects.equals(u.getPhone(), nextPhone)) {
            u.setPhone(nextPhone);
            u.setPhoneVerifiedAt(null);
            u.setSmsOtpEnabled(false);
            otpChallenges.findPendingForUpdate(userId, "SMS").forEach(challenge -> challenge.setConsumedAt(LocalDateTime.now()));
        }
        String normalized = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        if (!normalized.matches("[a-z0-9_]{3,40}")) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Username must be 3-40 characters and use letters, numbers or underscore");
        if (!normalized.equalsIgnoreCase(u.getUsername()) && users.existsByUsernameIgnoreCase(normalized))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Username is already taken");
        if (avatarUrl != null && !avatarUrl.isBlank()) {
            String value = avatarUrl.trim();
            if (!value.matches("/uploads/profile/[A-Za-z0-9-]+\\.(jpg|png|webp|avif)")) {
                try { java.net.URI uri = java.net.URI.create(value); if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) throw new IllegalArgumentException(); }
                catch (Exception e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Avatar URL must be a valid HTTPS URL or uploaded profile photo"); }
            }
            u.setAvatarUrl(value);
        } else { u.setAvatarUrl(null); }
        u.setUsername(normalized);
    }

    @Transactional(readOnly=true)
    public List<String> linkedProviders(Long userId) {
        return providers.findAllByUser_Id(userId).stream().map(UserAuthProvider::getProvider).sorted().toList();
    }

    @Transactional
    public void updateTheme(Long userId, String theme) {
        String normalized = theme == null ? "" : theme.toUpperCase(Locale.ROOT);
        if (!Set.of("LIGHT", "DARK", "SYSTEM").contains(normalized)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Theme must be LIGHT, DARK or SYSTEM");
        User u = userForUpdate(userId); u.setThemePreference(normalized);
    }

    @Transactional
    public void requestEmailChange(Long userId, String newEmail, String currentPassword) {
        if (!rateLimitService.allowRequest("ACCOUNT_EMAIL_CHANGE:" + userId, 3, java.time.Duration.ofHours(1), java.time.Duration.ofHours(1)))
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many email change requests. Try again later.");
        User u = userForUpdate(userId);
        String normalized = newEmail == null ? "" : newEmail.trim().toLowerCase(Locale.ROOT);
        if (!normalized.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$") || normalized.length() > 255) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a valid email address");
        if (u.getPasswordHash() == null || !passwordEncoder.matches(currentPassword, u.getPasswordHash())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        if (normalized.equals(u.getEmail())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This is already your email address");
        if (users.existsByEmail(normalized)) throw new ResponseStatusException(HttpStatus.CONFLICT, "Email address is already in use");
        String otp = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
        EmailChangeToken token = new EmailChangeToken(); token.setUser(u); token.setPendingEmail(normalized);
        token.setTokenHash(hmacOtp(u.getId() + ":" + normalized + ":" + otp)); token.setExpiresAt(LocalDateTime.now().plusMinutes(10));
        emailTokens.save(token); u.setPendingEmail(normalized);
        outbox.enqueueEmail("ACCOUNT_EMAIL_CHANGE_OTP", normalized, "Verify your new email address",
                "<h2>Verify your new email</h2><p>Your verification code is <strong>" + otp + "</strong>. It expires in 10 minutes.</p>");
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public void confirmEmailChange(Long userId, String otp) {
        if (!rateLimitService.allowRequest("ACCOUNT_EMAIL_CHANGE_VERIFY:" + userId, 5, java.time.Duration.ofMinutes(15), java.time.Duration.ofMinutes(15)))
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many verification attempts. Try again later.");
        User u = userForUpdate(userId);
        if (u.getPendingEmail() == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No email change is pending");
        String hash = hmacOtp(userId + ":" + u.getPendingEmail() + ":" + (otp == null ? "" : otp));
        EmailChangeToken token = emailTokens.findPendingForUpdate(userId, u.getPendingEmail()).stream().findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Verification code is invalid or expired"));
        if (token.getAttemptCount() >= 5 || !token.getExpiresAt().isAfter(LocalDateTime.now()) || !MessageDigest.isEqual(token.getTokenHash().getBytes(StandardCharsets.UTF_8), hash.getBytes(StandardCharsets.UTF_8))) {
            token.setAttemptCount(token.getAttemptCount() + 1); throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Verification code is invalid or expired");
        }
        if (users.existsByEmail(u.getPendingEmail())) throw new ResponseStatusException(HttpStatus.CONFLICT, "Email address is already in use");
        String previousEmail = u.getEmail();
        String updatedEmail = u.getPendingEmail();
        token.setUsedAt(LocalDateTime.now()); u.setEmail(updatedEmail); u.setPendingEmail(null); u.setEmailVerifiedAt(LocalDateTime.now());
        u.setTokenVersion(u.getTokenVersion() + 1); sessions.revokeAllActiveSessionsByUserId(userId, LocalDateTime.now());
        outbox.enqueueEmail("ACCOUNT_EMAIL_CHANGED_ALERT", previousEmail, "Your account email address was changed",
                "<h2>Email address changed</h2><p>The sign-in email for your account was changed. If you did not authorize this change, contact support immediately.</p>");
    }

    @Transactional
    public TotpSetup beginTotp(Long userId, String currentPassword) {
        User u = userForUpdate(userId);
        if (u.getPasswordHash() == null || !passwordEncoder.matches(currentPassword, u.getPasswordHash())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        if (u.isTotpEnabled()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Authenticator-based two-factor authentication is already enabled");
        byte[] bytes = new byte[20]; random.nextBytes(bytes); String secret = base32Encode(bytes);
        u.setTotpSecretCiphertext(encryption.encrypt(secret));
        u.setTotpLastUsedStep(null);
        String label = urlEncode(u.getEmail());
        return new TotpSetup(secret, "otpauth://totp/Electronics%20Store:" + label + "?secret=" + secret + "&issuer=Electronics%20Store&algorithm=SHA1&digits=6&period=30");
    }

    @Transactional
    public void confirmTotp(Long userId, String code) {
        if (!rateLimitService.allowRequest("ACCOUNT_TOTP_ENROLL:" + userId, 5, java.time.Duration.ofMinutes(15), java.time.Duration.ofMinutes(15)))
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many authenticator attempts. Try again later.");
        User u = userForUpdate(userId);
        if (u.getTotpSecretCiphertext() == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Authenticator code is invalid");
        Long acceptedStep = matchingTotpStep(encryption.decrypt(u.getTotpSecretCiphertext()), code);
        if (acceptedStep == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Authenticator code is invalid");
        u.setTotpLastUsedStep(acceptedStep);
        u.setTotpEnabled(true);
        outbox.enqueueEmail("ACCOUNT_TWO_FACTOR_ENABLED", u.getEmail(), "Two-factor authentication enabled",
                "<h2>Two-factor authentication enabled</h2><p>An authenticator app was enabled for your account.</p>");
    }

    @Transactional
    public void disableTotp(Long userId, String currentPassword, String code) {
        if (!rateLimitService.allowRequest("ACCOUNT_TOTP_DISABLE:" + userId, 5, java.time.Duration.ofMinutes(15), java.time.Duration.ofMinutes(15)))
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many authenticator attempts. Try again later.");
        User u = userForUpdate(userId);
        if (!u.isTotpEnabled() || u.getTotpSecretCiphertext() == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Two-factor authentication is not enabled");
        Long acceptedStep = matchingTotpStep(encryption.decrypt(u.getTotpSecretCiphertext()), code);
        if (u.getPasswordHash() == null || !passwordEncoder.matches(currentPassword, u.getPasswordHash()) || acceptedStep == null || (u.getTotpLastUsedStep() != null && acceptedStep <= u.getTotpLastUsedStep())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password or authenticator code is incorrect");
        u.setTotpEnabled(false); u.setTotpSecretCiphertext(null); u.setTotpLastUsedStep(null);
        outbox.enqueueEmail("ACCOUNT_TWO_FACTOR_DISABLED", u.getEmail(), "Two-factor authentication disabled",
                "<h2>Two-factor authentication disabled</h2><p>Authenticator-based sign-in protection was disabled for your account.</p>");
    }

    @Transactional
    public void requestSecondFactorSetup(Long userId, String channel, String currentPassword) {
        User user = userForUpdate(userId);
        if (user.getPasswordHash() == null || !passwordEncoder.matches(currentPassword, user.getPasswordHash()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        String normalized = channel == null ? "" : channel.toUpperCase(Locale.ROOT);
        if (!Set.of("EMAIL", "SMS").contains(normalized)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported verification method");
        if ("EMAIL".equals(normalized) && user.getEmailVerifiedAt() == null)
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Verify your email address before enabling email OTP");
        if ("SMS".equals(normalized) && (user.getPhone() == null || user.getPhone().isBlank()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Add a phone number to your profile first");
        if ("SMS".equals(normalized) && !user.getPhone().matches("\\+[1-9]\\d{7,14}"))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use an international E.164 phone number, for example +8801XXXXXXXXX");
        if (!rateLimitService.allowRequest("ACCOUNT_OTP_SETUP:" + userId + ":" + normalized, 3, java.time.Duration.ofMinutes(15), java.time.Duration.ofMinutes(15)))
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many verification code requests");
        issueOtp(user, normalized, "SETUP");
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public void confirmSecondFactorSetup(Long userId, String channel, String code) {
        User user = userForUpdate(userId);
        String normalized = channel == null ? "" : channel.toUpperCase(Locale.ROOT);
        if (!Set.of("EMAIL", "SMS").contains(normalized)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported verification method");
        verifyOtp(user, normalized, code, "SETUP");
        if ("EMAIL".equals(normalized)) user.setEmailOtpEnabled(true);
        else { user.setPhoneVerifiedAt(LocalDateTime.now()); user.setSmsOtpEnabled(true); }
        outbox.enqueueEmail("ACCOUNT_TWO_FACTOR_ENABLED", user.getEmail(), "Two-factor authentication enabled",
            "<h2>Two-factor authentication enabled</h2><p>An additional sign-in verification method was enabled for your account.</p>");
    }

    @Transactional
    public void disableSecondFactor(Long userId, String channel, String currentPassword) {
        User user = userForUpdate(userId);
        if (user.getPasswordHash() == null || !passwordEncoder.matches(currentPassword, user.getPasswordHash()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        if ("EMAIL".equalsIgnoreCase(channel)) {
            if (!user.isEmailOtpEnabled()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Email OTP is not enabled");
            user.setEmailOtpEnabled(false); otpChallenges.findPendingForUpdate(userId, "EMAIL").forEach(challenge -> challenge.setConsumedAt(LocalDateTime.now()));
        } else if ("SMS".equalsIgnoreCase(channel)) {
            if (!user.isSmsOtpEnabled()) throw new ResponseStatusException(HttpStatus.CONFLICT, "SMS OTP is not enabled");
            user.setSmsOtpEnabled(false); otpChallenges.findPendingForUpdate(userId, "SMS").forEach(challenge -> challenge.setConsumedAt(LocalDateTime.now()));
        }
        else throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported verification method");
        outbox.enqueueEmail("ACCOUNT_TWO_FACTOR_DISABLED", user.getEmail(), "Sign-in verification disabled",
            "<h2>Sign-in verification disabled</h2><p>An additional sign-in verification method was disabled for your account.</p>");
        appNotificationService.create(user.getId(), null, "LOGIN_SECURITY", "Sign-in verification disabled",
            "An additional sign-in verification method was disabled for your account.", "/account", null);
    }

    @Transactional
    public void requestLoginOtp(User user, String channel) {
        String normalized = channel == null ? "" : channel.toUpperCase(Locale.ROOT);
        if ("EMAIL".equals(normalized) && !user.isEmailOtpEnabled()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email OTP is not enabled");
        if ("SMS".equals(normalized) && (!user.isSmsOtpEnabled() || user.getPhoneVerifiedAt() == null)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "SMS OTP is not enabled");
        if (!Set.of("EMAIL", "SMS").contains(normalized)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported verification method");
        if (!rateLimitService.allowRequest("LOGIN_OTP:" + user.getId() + ":" + normalized, 5, java.time.Duration.ofMinutes(15), java.time.Duration.ofMinutes(15)))
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many verification code requests");
        issueOtp(user, normalized, "LOGIN");
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public boolean verifyLoginOtp(User user, String channel, String code) {
        String normalized = channel == null ? "" : channel.toUpperCase(Locale.ROOT);
        if ("EMAIL".equals(normalized) && !user.isEmailOtpEnabled()) return false;
        if ("SMS".equals(normalized) && !user.isSmsOtpEnabled()) return false;
        try { verifyOtp(userForUpdate(user.getId()), normalized, code, "LOGIN"); return true; }
        catch (ResponseStatusException ex) { return false; }
    }

    private void issueOtp(User user, String channel, String purpose) {
        LocalDateTime issuedAt = LocalDateTime.now();
        otpChallenges.findPendingForUpdate(user.getId(), channel).forEach(existing -> existing.setConsumedAt(issuedAt));
        String code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
        AccountOtpChallenge challenge = new AccountOtpChallenge();
        challenge.setUser(user); challenge.setChannel(channel); challenge.setPurpose(purpose);
        challenge.setCodeHash(hmacOtp(user.getId() + ":" + channel + ":" + purpose + ":" + code));
        challenge.setExpiresAt(LocalDateTime.now().plusMinutes(5));
        otpChallenges.save(challenge);
        String purposeLabel = "SETUP".equals(purpose) ? "verification setup" : "sign-in verification";
        if ("EMAIL".equals(channel)) {
            outbox.enqueueEmail("ACCOUNT_OTP_" + purpose, user.getEmail(), "Your " + purposeLabel + " code",
                "<h2>" + purposeLabel + "</h2><p>Your code is <strong>" + code + "</strong>. It expires in five minutes.</p>");
        } else {
            smsDelivery.send(user.getPhone(), "Your Electronics Platform " + purposeLabel + " code is " + code + ". It expires in 5 minutes.");
        }
    }

    private void verifyOtp(User user, String channel, String code, String purpose) {
        if (code == null || !code.matches("\\d{6}")) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Verification code is invalid or expired");
        AccountOtpChallenge challenge = otpChallenges.findPendingForUpdate(user.getId(), channel).stream().findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Verification code is invalid or expired"));
        String expected = hmacOtp(user.getId() + ":" + channel + ":" + purpose + ":" + code);
        if (!purpose.equals(challenge.getPurpose()) || challenge.getAttemptCount() >= 5 || !challenge.getExpiresAt().isAfter(LocalDateTime.now())
            || !MessageDigest.isEqual(challenge.getCodeHash().getBytes(StandardCharsets.UTF_8), expected.getBytes(StandardCharsets.UTF_8))) {
            challenge.setAttemptCount(challenge.getAttemptCount() + 1);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Verification code is invalid or expired");
        }
        challenge.setConsumedAt(LocalDateTime.now());
    }

    @Transactional
    public void requestDeactivation(Long userId, String currentPassword) {
        User u = userForUpdate(userId);
        if (u.getPasswordHash() == null || !passwordEncoder.matches(currentPassword, u.getPasswordHash())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        if (u.getRoles().stream().anyMatch(r -> "ADMIN".equals(r.getName()))) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator accounts cannot self-deactivate");
        u.setAccountStatus(AccountStatus.DISABLED); u.setTokenVersion(u.getTokenVersion() + 1);
        sessions.revokeAllActiveSessionsByUserId(userId, LocalDateTime.now());
        outbox.enqueueEmail("ACCOUNT_DEACTIVATED", u.getEmail(), "Your account was deactivated",
                "<h2>Account deactivated</h2><p>Your account has been disabled and active sessions were revoked.</p>");
    }

    @Transactional
    public void requestDeletion(Long userId, String currentPassword) {
        User u = userForUpdate(userId);
        if (u.getPasswordHash() == null || !passwordEncoder.matches(currentPassword, u.getPasswordHash())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        if (u.getRoles().stream().anyMatch(r -> "ADMIN".equals(r.getName()))) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrator accounts cannot request self-deletion");
        if (deletionRequests.existsByUser_IdAndStatus(userId, "PENDING")) throw new ResponseStatusException(HttpStatus.CONFLICT, "An account deletion request is already pending");
        AccountDeletionRequest request = new AccountDeletionRequest(); request.setUser(u); request.setStatus("PENDING"); deletionRequests.save(request);
        u.setAccountStatus(AccountStatus.DISABLED); u.setTokenVersion(u.getTokenVersion() + 1);
        sessions.revokeAllActiveSessionsByUserId(userId, LocalDateTime.now());
        outbox.enqueueEmail("ACCOUNT_DELETION_REQUESTED", u.getEmail(), "Your account deletion request was received",
                "<h2>Account deletion request received</h2><p>Your account has been disabled and your request is pending review. Order, payment, refund and audit records are retained where required by law and operational obligations.</p>");
        appNotificationService.notifyRole("ADMIN", userId, "ACCOUNT_DELETION_REQUEST", "Account deletion requested",
                "A customer requested account deletion. Review the request before processing.", "/admin/account-deletion-requests", "account-deletion-request:" + request.getId());
    }

    @Transactional
    public void completeDeletionRequest(Long requestId) {
        AccountDeletionRequest request = deletionRequests.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deletion request not found"));
        if (!"PENDING".equals(request.getStatus())) throw new ResponseStatusException(HttpStatus.CONFLICT, "Deletion request is no longer pending");
        User user = userForUpdate(request.getUser().getId());
        LocalDateTime now = LocalDateTime.now();
        sessions.revokeAllActiveSessionsByUserId(user.getId(), now);
        emailOutboxRepository.cancelPendingForRecipient(user.getEmail());
        appNotifications.deleteAllByRecipient_Id(user.getId());
        notificationPreferences.deleteById(user.getId());
        providers.deleteAllByUser_Id(user.getId());
        emailTokens.deleteAllByUser_Id(user.getId());
        otpChallenges.deleteAllByUser_Id(user.getId());
        webAuthnChallenges.deleteAllByUser_Id(user.getId());
        webAuthnCredentials.deleteAllByUser_Id(user.getId());
        for (Address address : addresses.findAllByUser_Id(user.getId())) {
            address.setFullName("Deleted account"); address.setPhone("0000000000");
            address.setAddressLine("Address withheld"); address.setArea(null); address.setCity("Withheld");
            address.setDistrict("Withheld"); address.setDivision(null); address.setPostalCode(null); address.setCountry("Bangladesh");
            address.setDefault(false);
        }
        user.setName("Deleted account"); user.setEmail("deleted+" + user.getId() + "@deleted.invalid");
        user.setUsername("deleted-" + user.getId()); user.setPhone(null); user.setAvatarUrl(null); user.setPendingEmail(null);
        user.setEmailVerifiedAt(null); user.setTotpEnabled(false); user.setTotpSecretCiphertext(null); user.setTotpLastUsedStep(null);
        user.setEmailOtpEnabled(false); user.setSmsOtpEnabled(false); user.setPhoneVerifiedAt(null);
        user.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString())); user.setLocalPasswordSet(false);
        user.setAccountStatus(AccountStatus.DISABLED); user.setTokenVersion(user.getTokenVersion() + 1);
        request.setStatus("COMPLETED"); request.setCompletedAt(now);
    }

    @Transactional
    public void rejectDeletionRequest(Long requestId) {
        AccountDeletionRequest request = deletionRequests.findByIdForUpdate(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deletion request not found"));
        if (!"PENDING".equals(request.getStatus())) throw new ResponseStatusException(HttpStatus.CONFLICT, "Deletion request is no longer pending");
        User user = userForUpdate(request.getUser().getId());
        user.setAccountStatus(AccountStatus.ACTIVE); user.setTokenVersion(user.getTokenVersion() + 1);
        request.setStatus("REJECTED"); request.setCancelledAt(LocalDateTime.now());
        outbox.enqueueEmail("ACCOUNT_DELETION_REQUEST_REJECTED", user.getEmail(), "Your account deletion request was not approved",
                "<h2>Deletion request not approved</h2><p>Your account has been reactivated. Please contact support if you need assistance.</p>");
    }

    @Transactional
    public void unlinkProvider(Long userId, String provider, String currentPassword) {
        User u = userForUpdate(userId); String key = provider.toUpperCase(Locale.ROOT);
        UserAuthProvider linked = providers.findByUser_IdAndProvider(userId, key).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Provider is not linked"));
        if (!u.isLocalPasswordSet()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Set a local password through password recovery before disconnecting a sign-in provider");
        if (u.getPasswordHash() == null || !passwordEncoder.matches(currentPassword, u.getPasswordHash())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        providers.delete(linked);
    }

    @Transactional
    public boolean verifyLoginTotp(User user, String code) {
        if (user == null) return false;
        User locked = userForUpdate(user.getId());
        if (!locked.isTotpEnabled() || locked.getTotpSecretCiphertext() == null) return false;
        Long acceptedStep = matchingTotpStep(encryption.decrypt(locked.getTotpSecretCiphertext()), code);
        if (acceptedStep == null || (locked.getTotpLastUsedStep() != null && acceptedStep <= locked.getTotpLastUsedStep())) return false;
        locked.setTotpLastUsedStep(acceptedStep);
        return true;
    }

    private User userForUpdate(Long id) { return users.findByIdForUpdate(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Account not found")); }
    private String hmacOtp(String value) {
        try {
            byte[] key = otpHmacSecret == null ? new byte[0] : otpHmacSecret.getBytes(StandardCharsets.UTF_8);
            if (key.length < 32) throw new IllegalStateException("EMAIL_OTP_HMAC_SECRET must contain at least 32 bytes");
            Mac mac = Mac.getInstance("HmacSHA256"); mac.init(new SecretKeySpec(key, "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) { throw new IllegalStateException("Unable to securely hash account email verification code", e); }
    }
    private Long matchingTotpStep(String secret, String code) {
        if (code == null || !code.matches("\\d{6}")) return null;
        long currentStep = System.currentTimeMillis() / 30_000L;
        for (long offset = -1; offset <= 1; offset++) {
            long candidate = currentStep + offset;
            if (candidate >= 0 && MessageDigest.isEqual(totp(secret, candidate).getBytes(StandardCharsets.US_ASCII), code.getBytes(StandardCharsets.US_ASCII))) return candidate;
        }
        return null;
    }
    private String totp(String secret, long counter) { try { byte[] key=base32Decode(secret); Mac mac=Mac.getInstance("HmacSHA1"); mac.init(new SecretKeySpec(key,"HmacSHA1")); byte[] h=mac.doFinal(ByteBuffer.allocate(8).putLong(counter).array()); int o=h[h.length-1]&15; int binary=((h[o]&127)<<24)|((h[o+1]&255)<<16)|((h[o+2]&255)<<8)|(h[o+3]&255); return String.format(Locale.ROOT,"%06d",binary%1_000_000); } catch(Exception e){ throw new IllegalStateException("Unable to verify authenticator code",e); } }
    private String base32Encode(byte[] data) { final char[] alphabet="ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".toCharArray(); StringBuilder out=new StringBuilder(); int buffer=0,bits=0; for(byte b:data){buffer=(buffer<<8)|(b&255);bits+=8;while(bits>=5){out.append(alphabet[(buffer>>(bits-5))&31]);bits-=5;}} if(bits>0)out.append(alphabet[(buffer<<(5-bits))&31]); return out.toString(); }
    private byte[] base32Decode(String value) { String s=value.replace("=","").toUpperCase(Locale.ROOT); byte[] out=new byte[s.length()*5/8]; int buffer=0,bits=0,index=0; for(char c:s.toCharArray()){int v="ABCDEFGHIJKLMNOPQRSTUVWXYZ234567".indexOf(c);if(v<0)throw new IllegalArgumentException("Invalid Base32");buffer=(buffer<<5)|v;bits+=5;if(bits>=8){out[index++]=(byte)(buffer>>(bits-8));bits-=8;}}return Arrays.copyOf(out,index); }
    private String urlEncode(String value) { return java.net.URLEncoder.encode(value, StandardCharsets.UTF_8); }
    public record SessionView(Long id, String deviceLabel, String userAgent, String ipAddress, LocalDateTime createdAt, LocalDateTime lastUsedAt, LocalDateTime expiresAt, boolean current) { }
    public record TotpSetup(String secret, String otpauthUri) { }
}
