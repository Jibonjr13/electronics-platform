package com.electronics.backend.service;

import com.electronics.backend.repository.EmailOutboxRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class EmailOutboxRecoveryService {

    private static final int STALE_TIMEOUT_MINUTES = 10;

    private final EmailOutboxRepository emailOutboxRepository;

    public EmailOutboxRecoveryService(
            EmailOutboxRepository emailOutboxRepository
    ) {
        this.emailOutboxRepository = emailOutboxRepository;
    }

    @Transactional
    public int recoverStaleEmails() {

        LocalDateTime now = LocalDateTime.now();

        LocalDateTime staleBefore =
                now.minusMinutes(STALE_TIMEOUT_MINUTES);

        return emailOutboxRepository.recoverStaleEmails(
                staleBefore,
                now
        );
    }
}