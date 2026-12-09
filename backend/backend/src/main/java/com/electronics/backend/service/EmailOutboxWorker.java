package com.electronics.backend.service;

import com.electronics.backend.entity.EmailOutbox;
import com.electronics.backend.enums.EmailOutboxStatus;
import com.electronics.backend.repository.EmailOutboxRepository;


import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

@Service
public class EmailOutboxWorker {

    private final EmailOutboxRepository emailOutboxRepository;

    public EmailOutboxWorker(
            EmailOutboxRepository emailOutboxRepository
    ) {
        this.emailOutboxRepository = emailOutboxRepository;
    }

    @Transactional
    public Optional<EmailOutbox> claimNextEmail() {

        LocalDateTime now = LocalDateTime.now();

        Optional<EmailOutbox> optionalEmail =
                emailOutboxRepository.findNextPendingEmail(now);

        if (optionalEmail.isEmpty()) {
            return Optional.empty();
        }

        EmailOutbox email = optionalEmail.get();

        email.setStatus(EmailOutboxStatus.PROCESSING);
        email.setLockedAt(now);
        email.setAttemptCount(email.getAttemptCount() + 1);

        emailOutboxRepository.save(email);

        return Optional.of(email);
    }




    @Transactional
    public void markEmailAsSent(Long emailId) {

        EmailOutbox email = emailOutboxRepository.findById(emailId)
                .orElseThrow(() ->
                        new IllegalStateException("Email outbox record not found")
                );

        email.setStatus(EmailOutboxStatus.SENT);
        email.setSentAt(LocalDateTime.now());
        email.setLockedAt(null);
        email.setLastError(null);

        emailOutboxRepository.save(email);
    }

    @Transactional
    public void scheduleRetry(Long emailId, String errorMessage) {

        EmailOutbox email = emailOutboxRepository.findById(emailId)
                .orElseThrow(() ->
                        new IllegalStateException("Email outbox record not found"));

        if (email.getAttemptCount() >= email.getMaxAttempts()) {

            email.setStatus(EmailOutboxStatus.FAILED);

        } else {

            long delaySeconds =
                    calculateRetryDelaySeconds(email.getAttemptCount());

            email.setStatus(EmailOutboxStatus.PENDING);

            email.setNextAttemptAt(
                    LocalDateTime.now().plusSeconds(delaySeconds)
            );
        }

        email.setLockedAt(null);

        String safeError = errorMessage == null
                ? "Email delivery failed"
                : errorMessage.replaceAll("[\\r\\n\\t]", " ");

        if (safeError.length() > 1000) {
            safeError = safeError.substring(0, 1000);
        }

        email.setLastError(safeError);

        emailOutboxRepository.save(email);
    }

    private long calculateRetryDelaySeconds(int attemptCount) {

        long exponent = Math.max(0L, (long) attemptCount - 1L);


        exponent = Math.min(exponent, 6L);

        long baseDelaySeconds = (1L << exponent) * 60L;


        long jitterSeconds =
                java.util.concurrent.ThreadLocalRandom.current()
                        .nextLong(0, 31);

        return baseDelaySeconds + jitterSeconds;
    }



    @Transactional
    public void retryFailedEmail(Long emailId) {

        EmailOutbox email = emailOutboxRepository.findById(emailId)
                .orElseThrow(() ->
                        new IllegalStateException("Email outbox record not found"));

        if (email.getStatus() != EmailOutboxStatus.FAILED) {
            throw new IllegalStateException(
                    "Only failed emails can be retried"
            );
        }

        // Reset retry information
        email.setStatus(EmailOutboxStatus.PENDING);
        email.setAttemptCount(0);
        email.setNextAttemptAt(LocalDateTime.now());

        // Clear previous failure information
        email.setLockedAt(null);
        email.setLastError(null);
        email.setSentAt(null);

        emailOutboxRepository.save(email);
    }
}
