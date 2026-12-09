package com.electronics.backend.controller;

import com.electronics.backend.entity.AppNotification;
import com.electronics.backend.entity.NotificationPreference;
import com.electronics.backend.entity.User;
import com.electronics.backend.repository.UserRepository;
import com.electronics.backend.service.AppNotificationService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.time.LocalDateTime;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
@PreAuthorize("isAuthenticated()")
public class AppNotificationController {
    private final AppNotificationService service;
    private final UserRepository users;
    public AppNotificationController(AppNotificationService service, UserRepository users) { this.service = service; this.users = users; }
    private Long userId(Jwt jwt) { return users.findByEmail(jwt.getSubject()).map(User::getId).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.UNAUTHORIZED)); }

    public record NotificationView(Long id, String type, String title, String message, String targetUrl, LocalDateTime createdAt, LocalDateTime readAt) {
        static NotificationView from(AppNotification n) { return new NotificationView(n.getId(), n.getType(), n.getTitle(), n.getMessage(), n.getTargetUrl(), n.getCreatedAt(), n.getReadAt()); }
    }
    public record PreferencesView(boolean inAppEnabled, boolean emailEnabled, boolean orderUpdates, boolean paymentUpdates,
            boolean shippingUpdates, boolean discussionUpdates, boolean promotions, boolean productPublications, boolean systemAlerts) {
        static PreferencesView from(NotificationPreference p) { return new PreferencesView(p.isInAppEnabled(), p.isEmailEnabled(), p.isOrderUpdates(), p.isPaymentUpdates(), p.isShippingUpdates(), p.isDiscussionUpdates(), p.isPromotions(), p.isProductPublications(), p.isSystemAlerts()); }
        NotificationPreference toEntity() { NotificationPreference p = new NotificationPreference(); p.setInAppEnabled(inAppEnabled); p.setEmailEnabled(emailEnabled); p.setOrderUpdates(orderUpdates); p.setPaymentUpdates(paymentUpdates); p.setShippingUpdates(shippingUpdates); p.setDiscussionUpdates(discussionUpdates); p.setPromotions(promotions); p.setProductPublications(productPublications); p.setSystemAlerts(systemAlerts); return p; }
    }

    @GetMapping public Page<NotificationView> list(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue="false") boolean unread, @RequestParam(defaultValue="0") int page,
            @RequestParam(defaultValue="20") int size) { return service.list(userId(jwt), unread, page, size).map(NotificationView::from); }
    @GetMapping("/unread-count") public Map<String, Long> count(@AuthenticationPrincipal Jwt jwt) { return Map.of("count", service.unreadCount(userId(jwt))); }
    @PutMapping("/{id}/read") public ResponseEntity<Void> read(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) { service.markRead(userId(jwt), id); return ResponseEntity.noContent().build(); }
    @PutMapping("/{id}/unread") public ResponseEntity<Void> unread(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) { service.markUnread(userId(jwt), id); return ResponseEntity.noContent().build(); }
    @PutMapping("/read-all") public ResponseEntity<Void> readAll(@AuthenticationPrincipal Jwt jwt) { service.markAllRead(userId(jwt)); return ResponseEntity.noContent().build(); }
    @DeleteMapping("/{id}") public ResponseEntity<Void> remove(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) { service.remove(userId(jwt), id); return ResponseEntity.noContent().build(); }
    @GetMapping("/preferences") public PreferencesView preferences(@AuthenticationPrincipal Jwt jwt) { return PreferencesView.from(service.getPreferences(userId(jwt))); }
    @PutMapping("/preferences") public PreferencesView updatePreferences(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PreferencesView request) { return PreferencesView.from(service.savePreferences(userId(jwt), request.toEntity())); }
}
