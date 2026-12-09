
package com.electronics.backend.entity;

import com.electronics.backend.enums.RefundInvestigationStatus;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "refund_investigations",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_refund_investigation_transaction",
            columnNames = "payment_transaction_id"
        )
    },
    indexes = {
        @Index(
            name = "idx_refund_investigation_status",
            columnList = "status, created_at"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class RefundInvestigation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "payment_transaction_id",
        nullable = false
    )
    private PaymentTransaction paymentTransaction;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "opened_by_user_id",
        nullable = false
    )
    private User openedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_to_user_id")
    private User assignedTo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RefundInvestigationStatus status =
        RefundInvestigationStatus.OPEN;

    @Column(nullable = false, length = 500)
    private String reason;

    @CreationTimestamp
    @Column(
        name = "created_at",
        nullable = false,
        updatable = false
    )
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "closed_at")
    private LocalDateTime closedAt;
}
