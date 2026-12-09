package com.electronics.backend.scheduler;

import com.electronics.backend.service.EmailOutboxDeliveryService;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;


@Component
@ConditionalOnProperty(
        name = "app.email-worker.enabled",
        havingValue = "true"
)
public class EmailOutboxDeliveryScheduler {

    private final EmailOutboxDeliveryService deliveryService;

    public EmailOutboxDeliveryScheduler(
            EmailOutboxDeliveryService deliveryService
    ) {
        this.deliveryService = deliveryService;
    }

    @Scheduled(fixedDelayString = "${app.email-worker.delay-ms:5000}")
    public void processEmails() {

        deliveryService.processNextEmail();
    }
}