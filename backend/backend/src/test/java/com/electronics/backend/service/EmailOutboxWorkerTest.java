package com.electronics.backend.service;

import com.electronics.backend.entity.EmailOutbox;
import com.electronics.backend.enums.EmailOutboxStatus;
import com.electronics.backend.repository.EmailOutboxRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailOutboxWorkerTest {

    @Mock
    private EmailOutboxRepository emailOutboxRepository;

    @InjectMocks
    private EmailOutboxWorker emailOutboxWorker;

    @Test
    void shouldClaimPendingEmailSuccessfully() {

        // Arrange

        EmailOutbox email = new EmailOutbox();

        email.setId(1L);
        email.setEventType("EMAIL_VERIFICATION");
        email.setRecipientEmail("customer@example.com");
        email.setSubject("Verify Your Email");
        email.setStatus(EmailOutboxStatus.PENDING);
        email.setAttemptCount(0);
        email.setMaxAttempts(5);

        when(emailOutboxRepository.findNextPendingEmail(any()))
                .thenReturn(Optional.of(email));

        when(emailOutboxRepository.save(any(EmailOutbox.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Act

        Optional<EmailOutbox> result =
                emailOutboxWorker.claimNextEmail();

        // Assert

        assertTrue(result.isPresent());

        EmailOutbox claimedEmail = result.get();

        assertEquals(
                EmailOutboxStatus.PROCESSING,
                claimedEmail.getStatus()
        );

        assertEquals(1, claimedEmail.getAttemptCount());

        assertNotNull(claimedEmail.getLockedAt());

        verify(emailOutboxRepository, times(1))
                .findNextPendingEmail(any());

        verify(emailOutboxRepository, times(1))
                .save(email);
    }

    @Test
    void shouldReturnEmptyWhenNoPendingEmailExists() {

        // Arrange

        when(emailOutboxRepository.findNextPendingEmail(any()))
                .thenReturn(Optional.empty());

        // Act

        Optional<EmailOutbox> result =
                emailOutboxWorker.claimNextEmail();

        // Assert

        assertTrue(result.isEmpty());

        verify(emailOutboxRepository, times(1))
                .findNextPendingEmail(any());

        verify(emailOutboxRepository, never())
                .save(any(EmailOutbox.class));
    }
}