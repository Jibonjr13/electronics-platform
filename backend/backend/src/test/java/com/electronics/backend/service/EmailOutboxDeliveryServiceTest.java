package com.electronics.backend.service;

import com.electronics.backend.entity.EmailOutbox;
import com.electronics.backend.security.EmailPayloadEncryptionService;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailOutboxDeliveryServiceTest {

    @Mock
    private EmailOutboxWorker emailOutboxWorker;

    @Mock
    private EmailPayloadEncryptionService encryptionService;

    @Mock
    private EmailService emailService;

    @InjectMocks
    private EmailOutboxDeliveryService deliveryService;

    private EmailOutbox createEmail() {

        EmailOutbox email = new EmailOutbox();

        email.setId(1L);
        email.setRecipientEmail("customer@example.com");
        email.setSubject("Verify Your Email");
        email.setPayloadCiphertext("encrypted-content");

        return email;
    }

    @Test
    void shouldSendEmailSuccessfully() {

        // Arrange

        EmailOutbox email = createEmail();

        when(emailOutboxWorker.claimNextEmail())
                .thenReturn(Optional.of(email));

        when(encryptionService.decrypt("encrypted-content"))
                .thenReturn("<h1>Hello Customer</h1>");

        // Act

        deliveryService.processNextEmail();

        // Assert

        verify(emailService).sendHtmlEmail(
                "customer@example.com",
                "Verify Your Email",
                "<h1>Hello Customer</h1>"
        );

        verify(emailOutboxWorker).markEmailAsSent(1L);

        verify(emailOutboxWorker, never())
                .scheduleRetry(anyLong(), anyString());
    }

    @Test
    void shouldScheduleRetryWhenEmailSendingFails() {

        // Arrange

        EmailOutbox email = createEmail();

        when(emailOutboxWorker.claimNextEmail())
                .thenReturn(Optional.of(email));

        when(encryptionService.decrypt("encrypted-content"))
                .thenReturn("<h1>Hello Customer</h1>");

        doThrow(new RuntimeException("SMTP failure"))
                .when(emailService)
                .sendHtmlEmail(
                        anyString(),
                        anyString(),
                        anyString()
                );

        // Act

        deliveryService.processNextEmail();

        // Assert

        verify(emailOutboxWorker).scheduleRetry(
                1L,
                "RuntimeException"
        );

        verify(emailOutboxWorker, never())
                .markEmailAsSent(anyLong());
    }

    @Test
    void shouldScheduleRetryWhenDecryptionFails() {

        // Arrange

        EmailOutbox email = createEmail();

        when(emailOutboxWorker.claimNextEmail())
                .thenReturn(Optional.of(email));

        when(encryptionService.decrypt("encrypted-content"))
                .thenThrow(new IllegalStateException("Decryption failed"));

        // Act

        deliveryService.processNextEmail();

        // Assert

        verify(emailService, never())
                .sendHtmlEmail(
                        anyString(),
                        anyString(),
                        anyString()
                );

        verify(emailOutboxWorker).scheduleRetry(
                1L,
                "IllegalStateException"
        );
    }

    @Test
    void shouldDoNothingWhenNoPendingEmailExists() {

        // Arrange

        when(emailOutboxWorker.claimNextEmail())
                .thenReturn(Optional.empty());

        // Act

        deliveryService.processNextEmail();

        // Assert

        verify(emailOutboxWorker)
                .claimNextEmail();

        verifyNoInteractions(
                encryptionService,
                emailService
        );

        verify(emailOutboxWorker, never())
                .markEmailAsSent(anyLong());

        verify(emailOutboxWorker, never())
                .scheduleRetry(anyLong(), anyString());
    }
}