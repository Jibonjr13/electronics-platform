package com.electronics.backend.scheduler;

import com.electronics.backend.service.EmailOutboxRecoveryService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        name = "app.email-worker.enabled",
        havingValue = "true"
)
public class EmailOutboxRecoveryScheduler {

    private static final Logger logger =
            LoggerFactory.getLogger(EmailOutboxRecoveryScheduler.class);

    private final EmailOutboxRecoveryService recoveryService;

    public EmailOutboxRecoveryScheduler(
            EmailOutboxRecoveryService recoveryService
    ) {
        this.recoveryService = recoveryService;
    }

    @Scheduled(fixedDelay = 60000)
    public void recoverStaleEmails() {

        int recoveredCount = recoveryService.recoverStaleEmails();

        if (recoveredCount > 0) {
            logger.info(
                    "Recovered {} stale email(s)",
                    recoveredCount
            );
        }
    }
}