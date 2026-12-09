package com.electronics.backend.service;

import com.electronics.backend.entity.EmailOutbox;
import com.electronics.backend.enums.EmailOutboxStatus;
import com.electronics.backend.repository.EmailOutboxRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailOutboxDlqTest {

    @Mock
    private EmailOutboxRepository emailOutboxRepository;

    private EmailOutboxWorker createWorker() {
        return new EmailOutboxWorker(emailOutboxRepository);
    }

    @Test
    void shouldRequeueFailedEmail() {

        EmailOutbox email = new EmailOutbox();

        email.setId(1L);
        email.setStatus(EmailOutboxStatus.FAILED);
        email.setAttemptCount(5);
        email.setMaxAttempts(5);
        email.setLastError("SMTP failure");

        when(emailOutboxRepository.findById(1L))
                .thenReturn(Optional.of(email));

        createWorker().retryFailedEmail(1L);

        ArgumentCaptor<EmailOutbox> captor =
                ArgumentCaptor.forClass(EmailOutbox.class);

        verify(emailOutboxRepository).save(captor.capture());

        EmailOutbox savedEmail = captor.getValue();

        assertEquals(
                EmailOutboxStatus.PENDING,
                savedEmail.getStatus()
        );

        assertEquals(0, savedEmail.getAttemptCount());

        assertNull(savedEmail.getLastError());
        assertNull(savedEmail.getLockedAt());
        assertNull(savedEmail.getSentAt());

        assertNotNull(savedEmail.getNextAttemptAt());
    }

    @Test
    void shouldRejectRetryForNonFailedEmail() {

        EmailOutbox email = new EmailOutbox();

        email.setId(1L);
        email.setStatus(EmailOutboxStatus.PENDING);

        when(emailOutboxRepository.findById(1L))
                .thenReturn(Optional.of(email));

        assertThrows(
                IllegalStateException.class,
                () -> createWorker().retryFailedEmail(1L)
        );

        verify(emailOutboxRepository, never()).save(any());
    }

    @Test
    void shouldThrowExceptionWhenEmailDoesNotExist() {

        when(emailOutboxRepository.findById(999L))
                .thenReturn(Optional.empty());

        assertThrows(
                IllegalStateException.class,
                () -> createWorker().retryFailedEmail(999L)
        );

        verify(emailOutboxRepository, never()).save(any());
    }
}