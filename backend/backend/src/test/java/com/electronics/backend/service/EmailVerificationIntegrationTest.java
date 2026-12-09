package com.electronics.backend.service;

import com.electronics.backend.entity.EmailOutbox;
import com.electronics.backend.entity.EmailVerificationToken;
import com.electronics.backend.entity.Role;
import com.electronics.backend.entity.User;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.repository.EmailOutboxRepository;
import com.electronics.backend.repository.EmailVerificationTokenRepository;
import com.electronics.backend.repository.RoleRepository;
import com.electronics.backend.repository.UserRepository;
import com.electronics.backend.security.EmailPayloadEncryptionService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class EmailVerificationIntegrationTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private EmailVerificationTokenRepository tokenRepository;

    @Autowired
    private EmailOutboxRepository outboxRepository;

    @Autowired
    private EmailVerificationTokenService tokenService;

    @Autowired
    private EmailPayloadEncryptionService encryptionService;

    @Test
    void shouldCreateAndVerifyEmailUsingRealDatabase() {

        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow(() ->
                        new IllegalStateException("CUSTOMER role not found"));

        String email = "integration-" + UUID.randomUUID() + "@example.com";

        User user = new User();
        user.setName("Integration Test User");
        user.setEmail(email);
        user.setPasswordHash("test-password-hash");
        user.setAccountStatus(AccountStatus.PENDING_VERIFICATION);
        user.setRoles(new HashSet<>(Set.of(customerRole)));

        User savedUser = userRepository.saveAndFlush(user);

        tokenService.createVerificationOtp(savedUser);

        EmailOutbox outbox = outboxRepository.findAll().stream()
                .filter(item -> email.equals(item.getRecipientEmail()))
                .filter(item -> "EMAIL_VERIFICATION_OTP".equals(item.getEventType()))
                .findFirst()
                .orElseThrow(() ->
                        new AssertionError("Verification email was not queued"));

        String decryptedHtml = encryptionService.decrypt(
                outbox.getPayloadCiphertext()
        );

        Matcher matcher = Pattern.compile(
                "(?s)<span[^>]*>\\s*(\\d{6})\\s*</span>"
        ).matcher(decryptedHtml);

        assertTrue(matcher.find(), "Email must contain a six-digit OTP");

        String otp = matcher.group(1);

        EmailVerificationToken savedToken =
                tokenRepository.findTopByUserIdOrderByCreatedAtDesc(
                        savedUser.getId()
                ).orElseThrow();

        assertNotNull(savedToken.getTokenHash());
        assertNotEquals(otp, savedToken.getTokenHash());
        assertEquals(0, savedToken.getAttemptCount());

        tokenService.verifyEmail(email, otp);

        User verifiedUser = userRepository.findById(savedUser.getId())
                .orElseThrow();

        assertEquals(AccountStatus.ACTIVE, verifiedUser.getAccountStatus());
        assertNotNull(verifiedUser.getEmailVerifiedAt());
        assertNotNull(savedToken.getUsedAt());
        assertEquals(1, savedToken.getAttemptCount());
    }
}