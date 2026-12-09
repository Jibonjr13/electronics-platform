package com.electronics.backend.service;

import com.electronics.backend.repository.EmailOutboxRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailOutboxRecoveryServiceTest {

    @Mock
    private EmailOutboxRepository emailOutboxRepository;

    @InjectMocks
    private EmailOutboxRecoveryService recoveryService;

    @Test
    void shouldRecoverStaleEmails() {

        // Arrange

        when(emailOutboxRepository.recoverStaleEmails(
                any(LocalDateTime.class),
                any(LocalDateTime.class)
        )).thenReturn(3);

        // Act

        int recoveredCount = recoveryService.recoverStaleEmails();

        // Assert

        assertEquals(3, recoveredCount);

        ArgumentCaptor<LocalDateTime> staleBeforeCaptor =
                ArgumentCaptor.forClass(LocalDateTime.class);

        ArgumentCaptor<LocalDateTime> currentTimeCaptor =
                ArgumentCaptor.forClass(LocalDateTime.class);

        verify(emailOutboxRepository).recoverStaleEmails(
                staleBeforeCaptor.capture(),
                currentTimeCaptor.capture()
        );

        LocalDateTime staleBefore = staleBeforeCaptor.getValue();
        LocalDateTime currentTime = currentTimeCaptor.getValue();

        assertEquals(
                10,
                java.time.Duration.between(
                        staleBefore,
                        currentTime
                ).toMinutes()
        );
    }

    @Test
    void shouldReturnZeroWhenNoEmailsAreRecovered() {

        // Arrange

        when(emailOutboxRepository.recoverStaleEmails(
                any(LocalDateTime.class),
                any(LocalDateTime.class)
        )).thenReturn(0);

        // Act

        int recoveredCount = recoveryService.recoverStaleEmails();

        // Assert

        assertEquals(0, recoveredCount);

        verify(emailOutboxRepository, times(1))
                .recoverStaleEmails(
                        any(LocalDateTime.class),
                        any(LocalDateTime.class)
                );
    }
}