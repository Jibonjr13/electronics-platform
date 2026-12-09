package com.electronics.backend.service;

import com.electronics.backend.entity.EmailOutbox;
import com.electronics.backend.enums.EmailOutboxStatus;
import com.electronics.backend.repository.EmailOutboxRepository;
import com.electronics.backend.security.EmailPayloadEncryptionService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailOutboxServiceTest {

    @Mock
    private EmailOutboxRepository emailOutboxRepository;

    @Test
    void shouldEncryptAndSaveEmailInOutbox() {

        // Arrange

        // Test-only AES-256 key
        byte[] testKey = new byte[32];

        String base64Key =
                Base64.getEncoder().encodeToString(testKey);

        EmailPayloadEncryptionService encryptionService =
                new EmailPayloadEncryptionService(base64Key);

        EmailOutboxService emailOutboxService =
                new EmailOutboxService(
                        emailOutboxRepository,
                        encryptionService,
                        "v1"
                );

        String htmlContent = "<h2>Welcome Customer</h2>";

        when(emailOutboxRepository.save(any(EmailOutbox.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act

        EmailOutbox result = emailOutboxService.enqueueEmail(
                "EMAIL_VERIFICATION",
                "customer@example.com",
                "Verify Your Email",
                htmlContent
        );

        // Assert

        ArgumentCaptor<EmailOutbox> captor =
                ArgumentCaptor.forClass(EmailOutbox.class);

        verify(emailOutboxRepository, times(1))
                .save(captor.capture());

        EmailOutbox savedEmail = captor.getValue();

        assertNotNull(result);

        assertEquals(
                "EMAIL_VERIFICATION",
                savedEmail.getEventType()
        );

        assertEquals(
                "customer@example.com",
                savedEmail.getRecipientEmail()
        );

        assertEquals(
                "Verify Your Email",
                savedEmail.getSubject()
        );

        assertNotEquals(
                htmlContent,
                savedEmail.getPayloadCiphertext()
        );

        assertEquals(
                htmlContent,
                encryptionService.decrypt(
                        savedEmail.getPayloadCiphertext()
                )
        );

        assertEquals(
                "v1",
                savedEmail.getEncryptionKeyVersion()
        );

        assertEquals(
                EmailOutboxStatus.PENDING,
                savedEmail.getStatus()
        );

        assertEquals(0, savedEmail.getAttemptCount());

        assertEquals(5, savedEmail.getMaxAttempts());

        assertNotNull(savedEmail.getNextAttemptAt());
    }
}