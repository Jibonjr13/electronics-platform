
package com.electronics.backend.entity;

import com.electronics.backend.enums.AdminUserAuditAction;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.NoArgsConstructor;

import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "admin_user_audit_logs",
    indexes = {
        @Index(
            name = "idx_admin_user_audit_target_created",
            columnList = "target_user_id, created_at, id"
        ),
        @Index(
            name = "idx_admin_user_audit_actor_created",
            columnList = "actor_user_id, created_at, id"
        ),
        @Index(
            name = "idx_admin_user_audit_created",
            columnList = "created_at, id"
        )
    }
)
@Getter
@NoArgsConstructor
public class AdminUserAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "actor_user_id",
        nullable = false,
        foreignKey = @ForeignKey(
            name = "fk_admin_user_audit_actor"
        )
    )
    private User actor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "target_user_id",
        nullable = false,
        foreignKey = @ForeignKey(
            name = "fk_admin_user_audit_target"
        )
    )
    private User target;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private AdminUserAuditAction action;

    @Column(name = "old_value", length = 1000)
    private String oldValue;

    @Column(name = "new_value", length = 1000)
    private String newValue;

    @Column(nullable = false, length = 1000)
    private String reason;

    @CreationTimestamp
    @Column(
        name = "created_at",
        nullable = false,
        updatable = false
    )
    private LocalDateTime createdAt;

    public AdminUserAuditLog(
            User actor,
            User target,
            AdminUserAuditAction action,
            String oldValue,
            String newValue,
            String reason
    ) {
        this.actor = actor;
        this.target = target;
        this.action = action;
        this.oldValue = oldValue;
        this.newValue = newValue;
        this.reason = reason;
    }
}
