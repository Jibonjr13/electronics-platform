package com.electronics.backend.service;

import com.electronics.backend.entity.EmailOutbox;
import com.electronics.backend.enums.EmailOutboxStatus;
import com.electronics.backend.repository.EmailOutboxRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailOutboxRetryTest {

    @Mock
    private EmailOutboxRepository emailOutboxRepository;

    private EmailOutboxWorker createWorker() {
        return new EmailOutboxWorker(emailOutboxRepository);
    }

    @Test
    void shouldUseExponentialRetryDelay() {

        int[] attempts = {1, 2, 3, 4};
        long[] expectedDelays = {1, 2, 4, 8};

        for (int i = 0; i < attempts.length; i++) {

            EmailOutbox email = new EmailOutbox();
            email.setId(1L);
            email.setAttemptCount(attempts[i]);
            email.setMaxAttempts(5);
            email.setStatus(EmailOutboxStatus.PROCESSING);

            when(emailOutboxRepository.findById(1L))
                    .thenReturn(Optional.of(email));

            LocalDateTime before = LocalDateTime.now();

            createWorker().scheduleRetry(1L, "SMTP failure");

            LocalDateTime after = LocalDateTime.now();

            ArgumentCaptor<EmailOutbox> captor =
                    ArgumentCaptor.forClass(EmailOutbox.class);

            verify(emailOutboxRepository)
                    .save(captor.capture());

            EmailOutbox savedEmail = captor.getValue();

            assertEquals(
                    EmailOutboxStatus.PENDING,
                    savedEmail.getStatus()
            );

            LocalDateTime earliestExpected =
            before.plusMinutes(expectedDelays[i]);

            LocalDateTime latestExpected =
                    after.plusMinutes(expectedDelays[i]).plusSeconds(30);

            assertFalse(
                    savedEmail.getNextAttemptAt().isBefore(earliestExpected)
            );

            assertFalse(
                    savedEmail.getNextAttemptAt().isAfter(latestExpected)
            );

                assertNull(savedEmail.getLockedAt());

                reset(emailOutboxRepository);
            }
    }

    @Test
    void shouldMarkEmailFailedAfterMaximumAttempts() {

        EmailOutbox email = new EmailOutbox();

        email.setId(1L);
        email.setAttemptCount(5);
        email.setMaxAttempts(5);
        email.setStatus(EmailOutboxStatus.PROCESSING);

        when(emailOutboxRepository.findById(1L))
                .thenReturn(Optional.of(email));

        createWorker().scheduleRetry(1L, "SMTP failure");

        ArgumentCaptor<EmailOutbox> captor =
                ArgumentCaptor.forClass(EmailOutbox.class);

        verify(emailOutboxRepository)
                .save(captor.capture());

        EmailOutbox savedEmail = captor.getValue();

        assertEquals(
                EmailOutboxStatus.FAILED,
                savedEmail.getStatus()
        );

        assertNull(savedEmail.getLockedAt());
    }
}