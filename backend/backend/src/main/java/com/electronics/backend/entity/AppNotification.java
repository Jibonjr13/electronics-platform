package com.electronics.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import java.time.LocalDateTime;

@Entity
@Table(name = "app_notifications", indexes = {
    @Index(name = "idx_app_notifications_recipient_created", columnList = "recipient_user_id,created_at"),
    @Index(name = "idx_app_notifications_recipient_read", columnList = "recipient_user_id,read_at")
})
@Getter @Setter
public class AppNotification {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "recipient_user_id", nullable = false) private User recipient;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "actor_user_id") private User actor;
    @Column(nullable = false, length = 60) private String type;
    @Column(nullable = false, length = 180) private String title;
    @Column(nullable = false, length = 1000) private String message;
    @Column(name = "target_url", length = 500) private String targetUrl;
    @Column(name = "dedupe_key", length = 190, unique = true) private String dedupeKey;
    @Column(name = "read_at") private LocalDateTime readAt;
    @Column(name = "visible_in_app", nullable = false) private boolean visibleInApp = true;
    @CreationTimestamp @Column(name = "created_at", nullable = false, updatable = false) private LocalDateTime createdAt;
}
