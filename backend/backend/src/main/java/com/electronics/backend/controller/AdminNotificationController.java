package com.electronics.backend.controller;

import com.electronics.backend.service.AppNotificationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/notifications")
@PreAuthorize("hasRole('ADMIN')")
public class AdminNotificationController {
    private final AppNotificationService notifications;
    public AdminNotificationController(AppNotificationService notifications) { this.notifications = notifications; }
    public record PromotionRequest(@NotBlank @Size(max=180) String title, @NotBlank @Size(max=1000) String message,
            @Size(max=500) String targetUrl, @NotBlank @Size(max=80) String campaignId) { }
    public record SystemAlertRequest(@NotBlank @Size(max=180) String title, @NotBlank @Size(max=1000) String message,
            @Size(max=500) String targetUrl, @NotBlank @Size(max=80) String alertId) { }
    @PostMapping("/system-alerts")
    public ResponseEntity<Void> broadcastSystemAlert(@Valid @RequestBody SystemAlertRequest request) {
        String key = request.alertId().trim().replaceAll("[^A-Za-z0-9_-]", "");
        if (key.length() < 3) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "Alert ID must contain at least three safe characters");
        notifications.notifyRole("ADMIN", null, "SYSTEM_ALERT", request.title().trim(), request.message().trim(), request.targetUrl(), "system-alert:" + key);
        return ResponseEntity.accepted().build();
    }

    @PostMapping("/promotions")
    public ResponseEntity<Void> broadcastPromotion(@Valid @RequestBody PromotionRequest request) {
        String key = request.campaignId().trim().replaceAll("[^A-Za-z0-9_-]", "");
        if (key.length() < 3) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "Campaign ID must contain at least three safe characters");
        notifications.notifyRole("CUSTOMER", null, "PROMOTION", request.title().trim(), request.message().trim(), request.targetUrl(), "promotion:" + key);
        return ResponseEntity.accepted().build();
    }
}
