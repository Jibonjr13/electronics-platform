package com.electronics.backend.service;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import java.time.LocalDateTime;

@Service
public class NotificationRealtimePublisher {
    private final SimpMessagingTemplate messaging;
    public NotificationRealtimePublisher(SimpMessagingTemplate messaging) { this.messaging = messaging; }
    public void publish(String recipientEmail, NotificationEvent event) {
        messaging.convertAndSendToUser(recipientEmail, "/queue/notifications", event);
    }
    public record NotificationEvent(Long id, String type, String title, String message, String targetUrl, LocalDateTime createdAt) { }
}
