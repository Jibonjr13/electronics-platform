package com.electronics.backend.service;

import com.electronics.backend.entity.AppNotification;
import com.electronics.backend.entity.NotificationPreference;
import com.electronics.backend.entity.User;
import com.electronics.backend.repository.AppNotificationRepository;
import com.electronics.backend.repository.NotificationPreferenceRepository;
import com.electronics.backend.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
public class AppNotificationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(AppNotificationService.class);
    private final AppNotificationRepository notifications;
    private final UserRepository users;
    private final NotificationPreferenceRepository preferences;
    private final EmailOutboxService emailOutbox;
    private final NotificationRealtimePublisher realtimePublisher;

    public AppNotificationService(AppNotificationRepository notifications, UserRepository users,
            NotificationPreferenceRepository preferences, EmailOutboxService emailOutbox,
            NotificationRealtimePublisher realtimePublisher) {
        this.notifications = notifications;
        this.users = users;
        this.preferences = preferences;
        this.emailOutbox = emailOutbox;
        this.realtimePublisher = realtimePublisher;
    }

    @Transactional
    public void create(Long recipientId, Long actorId, String type, String title,
            String message, String targetUrl, String dedupeKey) {
        createInternal(recipientId, actorId, type, title, message, targetUrl, dedupeKey, true);
    }

    @Transactional
    public void createInAppOnly(Long recipientId, Long actorId, String type, String title,
            String message, String targetUrl, String dedupeKey) {
        createInternal(recipientId, actorId, type, title, message, targetUrl, dedupeKey, false);
    }

    private void createInternal(Long recipientId, Long actorId, String type, String title,
            String message, String targetUrl, String dedupeKey, boolean sendEmail) {
        if (recipientId == null || recipientId.equals(actorId)) return;
        if (dedupeKey != null && notifications.existsByDedupeKey(dedupeKey)) return;
        User recipient = users.findByIdWithRoles(recipientId).orElse(null);
        if (recipient == null || recipient.getAccountStatus() != com.electronics.backend.enums.AccountStatus.ACTIVE) return;
        NotificationPreference pref = preferences.findById(recipientId).orElseGet(() -> {
            NotificationPreference p = new NotificationPreference(); p.setUserId(recipientId); return p;
        });
        boolean categoryEnabled = categoryEnabled(pref, type);
        boolean inAppAllowed = pref.isInAppEnabled() && categoryEnabled;
        boolean emailAllowed = sendEmail && pref.isEmailEnabled() && categoryEnabled;
        if (!inAppAllowed && !emailAllowed) return;
        AppNotification n = new AppNotification();
        n.setRecipient(recipient);
        if (actorId != null) users.findById(actorId).ifPresent(n::setActor);
        n.setType(type); n.setTitle(title); n.setMessage(message); n.setTargetUrl(safeTarget(targetUrl)); n.setDedupeKey(dedupeKey);
        n.setVisibleInApp(inAppAllowed);
        if (inAppAllowed || (emailAllowed && dedupeKey != null)) {
            AppNotification saved;
            if (dedupeKey == null) {
                saved = notifications.save(n);
            } else {
                LocalDateTime hiddenReadAt = inAppAllowed ? null : LocalDateTime.now();
                int inserted = notifications.insertIdempotent(recipientId, actorId, type, title, message, n.getTargetUrl(), dedupeKey, hiddenReadAt, inAppAllowed);
                if (inserted == 0) return;
                saved = notifications.findByDedupeKey(dedupeKey).orElse(null);
                if (saved == null) return;
            }
            if (inAppAllowed) {
                LocalDateTime createdAt = saved.getCreatedAt() == null ? LocalDateTime.now() : saved.getCreatedAt();
                var event = new NotificationRealtimePublisher.NotificationEvent(saved.getId(), saved.getType(), saved.getTitle(), saved.getMessage(), saved.getTargetUrl(), createdAt);
                if (org.springframework.transaction.support.TransactionSynchronizationManager.isSynchronizationActive()) {
                    org.springframework.transaction.support.TransactionSynchronizationManager.registerSynchronization(new org.springframework.transaction.support.TransactionSynchronization() {
                        @Override public void afterCommit() {
                        try { realtimePublisher.publish(recipient.getEmail(), event); }
                        catch (RuntimeException exception) { log.warn("Unable to publish notification {} over WebSocket", event.id(), exception); }
                    }
                    });
                }
            }
        }
        if (emailAllowed) {
            String html = "<h2>" + escape(title) + "</h2><p>" + escape(message) + "</p>";
            emailOutbox.enqueueEmail("APP_NOTIFICATION_" + type.toUpperCase(Locale.ROOT), recipient.getEmail(), title, html);
        }
    }

    @Transactional
    public void notifyRole(String roleName, Long actorId, String type, String title,
            String message, String targetUrl, String dedupeKey) {
        notifyRoleInternal(roleName, actorId, type, title, message, targetUrl, dedupeKey, false);
    }

    /** Sends role notifications only to the in-app notification center; no email is queued. */
    @Transactional
    public void notifyRoleInAppOnly(String roleName, Long actorId, String type, String title,
            String message, String targetUrl, String dedupeKey) {
        notifyRoleInternal(roleName, actorId, type, title, message, targetUrl, dedupeKey, true);
    }

    private void notifyRoleInternal(String roleName, Long actorId, String type, String title,
            String message, String targetUrl, String dedupeKey, boolean inAppOnly) {
        List<User> recipients = users.findAllByRoles_NameAndAccountStatus(roleName, com.electronics.backend.enums.AccountStatus.ACTIVE);
        for (User recipient : recipients) {
            String recipientKey = dedupeKey == null ? null : dedupeKey + ":" + recipient.getId();
            if (inAppOnly) createInAppOnly(recipient.getId(), actorId, type, title, message, targetUrl, recipientKey);
            else create(recipient.getId(), actorId, type, title, message, targetUrl, recipientKey);
        }
    }

    @Transactional
    public void discussionComment(User actor, Long parentOwnerId, Long commentId, Long productId, boolean reply) {
        String url = "/products/" + productId + "#discussion-" + commentId;
        if (reply && parentOwnerId != null) {
            create(parentOwnerId, actor.getId(), "DISCUSSION_REPLY", "New reply to your discussion",
                    actor.getName() + " replied to your comment.", url, "discussion-reply:" + commentId + ":" + parentOwnerId);
        } else {
            notifyRole("ADMIN", actor.getId(), "DISCUSSION_COMMENT", "New product discussion comment",
                    actor.getName() + " posted a comment on a product.", url, "discussion-comment:" + commentId);
        }
    }

    @Transactional(readOnly = true)
    public Page<AppNotification> list(Long userId, boolean unread, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), Math.min(50, Math.max(1, size)));
        return unread ? notifications.findAllByRecipient_IdAndVisibleInAppTrueAndReadAtIsNullOrderByCreatedAtDescIdDesc(userId, pageable)
                : notifications.findAllByRecipient_IdAndVisibleInAppTrueOrderByCreatedAtDescIdDesc(userId, pageable);
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) { return notifications.countByRecipient_IdAndVisibleInAppTrueAndReadAtIsNull(userId); }

    @Transactional
    public void markRead(Long userId, Long id) {
        if (!notifications.existsByIdAndRecipient_IdAndVisibleInAppTrue(id, userId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        notifications.markRead(id, userId, LocalDateTime.now());
    }

    @Transactional
    public void markUnread(Long userId, Long id) {
        if (!notifications.existsByIdAndRecipient_IdAndVisibleInAppTrue(id, userId)) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        notifications.markUnread(id, userId);
    }

    @Transactional
    public void markAllRead(Long userId) { notifications.markAllRead(userId, LocalDateTime.now()); }

    @Transactional
    public void remove(Long userId, Long id) {
        if (notifications.deleteVisibleByIdAndRecipient(id, userId) == 0) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
    }

    @Transactional(readOnly = true)
    public NotificationPreference getPreferences(Long userId) {
        return preferences.findById(userId).orElseGet(() -> { NotificationPreference p = new NotificationPreference(); p.setUserId(userId); return p; });
    }

    @Transactional
    public NotificationPreference savePreferences(Long userId, NotificationPreference update) {
        NotificationPreference current = preferences.findById(userId).orElseGet(() -> { NotificationPreference p = new NotificationPreference(); p.setUserId(userId); return p; });
        current.setInAppEnabled(update.isInAppEnabled()); current.setEmailEnabled(update.isEmailEnabled());
        current.setOrderUpdates(update.isOrderUpdates()); current.setPaymentUpdates(update.isPaymentUpdates());
        current.setShippingUpdates(update.isShippingUpdates()); current.setDiscussionUpdates(update.isDiscussionUpdates());
        current.setPromotions(update.isPromotions()); current.setProductPublications(update.isProductPublications()); current.setSystemAlerts(update.isSystemAlerts());
        return preferences.save(current);
    }

    @Transactional(readOnly = true)
    public boolean emailAllowed(Long userId, String type) {
        NotificationPreference pref = preferences.findById(userId).orElseGet(() -> { NotificationPreference p = new NotificationPreference(); p.setUserId(userId); return p; });
        return pref.isEmailEnabled() && categoryEnabled(pref, type);
    }

    private boolean categoryEnabled(NotificationPreference p, String type) {
        if (type.contains("ORDER")) return p.isOrderUpdates();
        if (type.contains("PAYMENT") || type.contains("REFUND")) return p.isPaymentUpdates();
        if (type.contains("SHIPMENT") || type.contains("SHIPPING")) return p.isShippingUpdates();
        if (type.contains("DISCUSSION") || type.contains("REPLY") || type.contains("REVIEW")) return p.isDiscussionUpdates();
        if (type.contains("PRODUCT_PUBLISHED")) return p.isProductPublications();
        if (type.contains("PROMO")) return p.isPromotions();
        return p.isSystemAlerts();
    }

    private String safeTarget(String target) {
        if (target == null || target.isBlank()) return null;
        return target.startsWith("/") && !target.startsWith("//") ? target : null;
    }
    private String escape(String value) { return org.springframework.web.util.HtmlUtils.htmlEscape(value == null ? "" : value); }
}
