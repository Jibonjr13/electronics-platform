package com.electronics.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "notification_preferences")
@Getter @Setter @NoArgsConstructor
public class NotificationPreference {
    @Id
    @Column(name = "user_id")
    private Long userId;

    @Column(name = "in_app_enabled", nullable = false)
    private boolean inAppEnabled = true;

    @Column(name = "email_enabled", nullable = false)
    private boolean emailEnabled = true;

    @Column(name = "order_updates", nullable = false)
    private boolean orderUpdates = true;

    @Column(name = "payment_updates", nullable = false)
    private boolean paymentUpdates = true;

    @Column(name = "shipping_updates", nullable = false)
    private boolean shippingUpdates = true;

    @Column(name = "discussion_updates", nullable = false)
    private boolean discussionUpdates = true;

    @Column(name = "promotions", nullable = false)
    private boolean promotions = false;

    @Column(name = "product_publications", nullable = false)
    private boolean productPublications = true;

    @Column(name = "system_alerts", nullable = false)
    private boolean systemAlerts = true;
}
