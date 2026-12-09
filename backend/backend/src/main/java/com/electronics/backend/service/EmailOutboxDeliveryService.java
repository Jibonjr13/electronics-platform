package com.electronics.backend.service;

import com.electronics.backend.entity.EmailOutbox;
import com.electronics.backend.security.EmailPayloadEncryptionService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class EmailOutboxDeliveryService {

    private static final Logger logger =
            LoggerFactory.getLogger(EmailOutboxDeliveryService.class);

    private final EmailOutboxWorker emailOutboxWorker;
    private final EmailPayloadEncryptionService encryptionService;
    private final EmailService emailService;

    public EmailOutboxDeliveryService(
            EmailOutboxWorker emailOutboxWorker,
            EmailPayloadEncryptionService encryptionService,
            EmailService emailService
    ) {
        this.emailOutboxWorker = emailOutboxWorker;
        this.encryptionService = encryptionService;
        this.emailService = emailService;
    }

    public void processNextEmail() {

        Optional<EmailOutbox> optionalEmail =
                emailOutboxWorker.claimNextEmail();

        if (optionalEmail.isEmpty()) {
            return;
        }

        EmailOutbox email = optionalEmail.get();

        try {

            String htmlContent = encryptionService.decrypt(
                    email.getPayloadCiphertext()
            );

            emailService.sendHtmlEmail(
                    email.getRecipientEmail(),
                    email.getSubject(),
                    htmlContent
            );

            emailOutboxWorker.markEmailAsSent(email.getId());

            logger.info(
                    "Email sent successfully. Outbox ID: {}",
                    email.getId()
            );

        } catch (RuntimeException exception) {

            logger.error(
                    "Email delivery failed. Outbox ID: {}",
                    email.getId()
            );

            emailOutboxWorker.scheduleRetry(
                    email.getId(),
                    exception.getClass().getSimpleName()
            );
        }
    }
}