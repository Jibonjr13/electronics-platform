package com.electronics.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import java.time.LocalDateTime;

@Entity
@Table(name = "account_deletion_requests", indexes = @Index(name = "idx_account_deletion_status", columnList = "status,requested_at"))
@Getter @Setter @NoArgsConstructor
public class AccountDeletionRequest {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id", nullable = false) private User user;
    @Column(nullable = false, length = 20) private String status = "PENDING";
    @CreationTimestamp @Column(name = "requested_at", nullable = false, updatable = false) private LocalDateTime requestedAt;
    @Column(name = "cancelled_at") private LocalDateTime cancelledAt;
    @Column(name = "completed_at") private LocalDateTime completedAt;
}
