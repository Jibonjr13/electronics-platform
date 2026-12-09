
package com.electronics.backend.service;

import com.electronics.backend.dto.ForgotPasswordRequest;
import com.electronics.backend.dto.ForgotPasswordResponse;
import com.electronics.backend.entity.EmailOutbox;
import com.electronics.backend.entity.Role;
import com.electronics.backend.entity.User;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.enums.EmailOutboxStatus;
import com.electronics.backend.repository.EmailOutboxRepository;
import com.electronics.backend.repository.RoleRepository;
import com.electronics.backend.repository.UserRepository;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class ForgotPasswordIntegrationTest {

    @Autowired
    private ForgotPasswordService forgotPasswordService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private EmailOutboxRepository emailOutboxRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private static final String MESSAGE =
            "If an account exists for this email, password reset instructions will be sent.";

    @Test
    void shouldQueueEncryptedResetEmailForActiveUser() {

        // 1. Find CUSTOMER role
        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        // 2. Create an active verified user
        String email = "forgot-" + UUID.randomUUID() + "@example.com";

        User user = new User();

        user.setName("Forgot Password Test User");
        user.setEmail(email);
        user.setPasswordHash(
                passwordEncoder.encode("OldPassword123!")
        );
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(LocalDateTime.now());
        user.setFailedLoginAttempts(0);
        user.setRoles(new HashSet<>(List.of(customerRole)));

        userRepository.save(user);

        // 3. Request forgot password
        ForgotPasswordRequest request =
                new ForgotPasswordRequest(email);

        ForgotPasswordResponse response =
                forgotPasswordService.forgotPassword(request);

        // 4. Verify generic response
        assertEquals(MESSAGE, response.message());

        // 5. Find queued email
        List<EmailOutbox> emails =
                emailOutboxRepository.findAll()
                        .stream()
                        .filter(item ->
                                item.getRecipientEmail().equals(email)
                        )
                        .toList();

        assertEquals(1, emails.size());

        EmailOutbox queuedEmail = emails.get(0);

        // 6. Verify outbox data
        assertEquals("PASSWORD_RESET", queuedEmail.getEventType());

        assertEquals(email, queuedEmail.getRecipientEmail());

        assertEquals(
                "Reset Your Electronics Platform Password",
                queuedEmail.getSubject()
        );

        assertEquals(
                EmailOutboxStatus.PENDING,
                queuedEmail.getStatus()
        );

        assertEquals(0, queuedEmail.getAttemptCount());

        assertEquals(5, queuedEmail.getMaxAttempts());

        // 7. Verify encrypted payload exists
        assertNotNull(queuedEmail.getPayloadCiphertext());

        assertFalse(queuedEmail.getPayloadCiphertext().isBlank());

        assertNotNull(queuedEmail.getEncryptionKeyVersion());
    }

    @Test
    void shouldNotCreateEmailForUnknownUser() {

        // 1. Generate an email that does not exist
        String unknownEmail =
                "unknown-" + UUID.randomUUID() + "@example.com";

        // 2. Request forgot password
        ForgotPasswordResponse response =
                forgotPasswordService.forgotPassword(
                        new ForgotPasswordRequest(unknownEmail)
                );

        // 3. Verify generic response
        assertEquals(MESSAGE, response.message());

        // 4. Verify no email was queued
        List<EmailOutbox> emails =
                emailOutboxRepository.findAll()
                        .stream()
                        .filter(item ->
                                item.getRecipientEmail().equals(unknownEmail)
                        )
                        .toList();

        assertTrue(emails.isEmpty());
    }
}
