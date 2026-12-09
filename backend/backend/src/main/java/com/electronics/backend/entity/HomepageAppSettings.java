package com.electronics.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "homepage_app_settings")
@Getter
@Setter
@NoArgsConstructor
public class HomepageAppSettings {

    @Id
    private Long id = 1L;

    @Column(nullable = false)
    private boolean enabled = false;

    @Column(name = "qr_image_url", length = 700)
    private String qrImageUrl;

    @Column(name = "play_store_url", length = 700)
    private String playStoreUrl;

    @Column(name = "app_store_url", length = 700)
    private String appStoreUrl;

    @Column(name = "web_app_url", length = 700)
    private String webAppUrl;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}