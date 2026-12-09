package com.electronics.backend.entity;
import com.electronics.backend.enums.AccountStatus;
import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.util.Set;
import java.util.HashSet;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, unique = true, length = 255)
    private String email;

    @Column(name = "password_hash", nullable = false)
    private String passwordHash;

    @Column(length = 20)
    private String phone;

    @Column(nullable = false, unique = true, length = 40)
    private String username;

    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    @Column(name = "marketplace_restricted", nullable = false)
    private boolean marketplaceRestricted = false;

    @Column(name = "theme_preference", nullable = false, length = 10)
    private String themePreference = "SYSTEM";

    @Column(name = "totp_secret_ciphertext", length = 512)
    private String totpSecretCiphertext;

    @Column(name = "totp_enabled", nullable = false)
    private boolean totpEnabled = false;

    @Column(name = "totp_last_used_step")
    private Long totpLastUsedStep;

    @Column(name = "local_password_set", nullable = false)
    private boolean localPasswordSet = true;

    @Column(name = "pending_email", length = 255)
    private String pendingEmail;

    @Column(name = "email_otp_enabled", nullable = false)
    private boolean emailOtpEnabled = false;

    @Column(name = "sms_otp_enabled", nullable = false)
    private boolean smsOtpEnabled = false;

    @Column(name = "phone_verified_at")
    private LocalDateTime phoneVerifiedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "account_status", nullable = false, length = 30)
    private AccountStatus accountStatus;

    @Column(name = "email_verified_at")
    private LocalDateTime emailVerifiedAt;

    @Column(name = "failed_login_attempts", nullable = false)
    private Integer failedLoginAttempts = 0;

    @Column(name = "locked_until")
    private LocalDateTime lockedUntil;

    @Column(name = "password_changed_at")
    private LocalDateTime passwordChangedAt;

    @Column(name = "token_version", nullable = false)
    private Integer tokenVersion = 0;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void ensureAccountDefaults() {
        if (username == null || username.isBlank()) {
            username = "user-" + java.util.UUID.randomUUID().toString().substring(0, 12);
        }
        if (themePreference == null || themePreference.isBlank()) themePreference = "SYSTEM";
        if (totpEnabled && totpSecretCiphertext == null) totpEnabled = false;
    }

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "user_roles",
        joinColumns = @JoinColumn(name = "user_id"),
        inverseJoinColumns = @JoinColumn(name = "role_id")
    )
    private Set<Role> roles = new HashSet<>();
}
