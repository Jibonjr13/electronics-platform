package com.electronics.backend.service;

import com.electronics.backend.entity.EmailOutbox;
import com.electronics.backend.enums.EmailOutboxStatus;
import com.electronics.backend.repository.EmailOutboxRepository;
import com.electronics.backend.security.EmailPayloadEncryptionService;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

@Service
public class EmailOutboxService {

    private final EmailOutboxRepository emailOutboxRepository;
    private final EmailPayloadEncryptionService encryptionService;
    private final String encryptionKeyVersion;

    public EmailOutboxService(
            EmailOutboxRepository emailOutboxRepository,
            EmailPayloadEncryptionService encryptionService,
            @Value("${app.security.email-encryption-key-version}") String encryptionKeyVersion
    ) {
        this.emailOutboxRepository = emailOutboxRepository;
        this.encryptionService = encryptionService;
        this.encryptionKeyVersion = encryptionKeyVersion;
    }

    @Transactional
    public EmailOutbox enqueueEmail(
            String eventType,
            String recipientEmail,
            String subject,
            String htmlContent
    ) {
        String encryptedContent = encryptionService.encrypt(htmlContent);

        EmailOutbox emailOutbox = new EmailOutbox();

        emailOutbox.setEventType(eventType);
        emailOutbox.setRecipientEmail(recipientEmail);
        emailOutbox.setSubject(subject);
        emailOutbox.setPayloadCiphertext(encryptedContent);
        emailOutbox.setEncryptionKeyVersion(encryptionKeyVersion);
        emailOutbox.setStatus(EmailOutboxStatus.PENDING);
        emailOutbox.setAttemptCount(0);
        emailOutbox.setMaxAttempts(5);
        emailOutbox.setNextAttemptAt(LocalDateTime.now());

        return emailOutboxRepository.save(emailOutbox);
    }
}