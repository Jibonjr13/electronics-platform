
package com.electronics.backend.entity;

import com.electronics.backend.enums.PaymentMethod;
import com.electronics.backend.enums.PaymentStatus;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
    name = "payments",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_payments_order",
            columnNames = "order_id"
        )
    },
    indexes = {
        @Index(
            name = "idx_payments_status",
            columnList = "status"
        ),
        @Index(
            name = "idx_payments_risk_review",
            columnList = "risk_review_required, status"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ==============================
    // Order Relationship
    // ==============================

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "order_id",
        nullable = false,
        unique = true
    )
    private Order order;

    // ==============================
    // Payment Information
    // ==============================

    @Enumerated(EnumType.STRING)
    @Column(
        name = "payment_method",
        nullable = false,
        length = 30
    )
    private PaymentMethod paymentMethod;

    @Column(length = 50)
    private String gateway;

    @Column(name = "gateway_channel", length = 50)
    private String gatewayChannel;

    @Column(
        nullable = false,
        precision = 12,
        scale = 2
    )
    private BigDecimal amount;

    @Column(
        name = "amount_paid",
        nullable = false,
        precision = 12,
        scale = 2
    )
    private BigDecimal amountPaid = BigDecimal.ZERO;

    @Column(
        name = "amount_refunded",
        nullable = false,
        precision = 12,
        scale = 2
    )
    private BigDecimal amountRefunded = BigDecimal.ZERO;

    @Column(nullable = false, length = 3)
    private String currency = "BDT";

    @Enumerated(EnumType.STRING)
    @Column(
        nullable = false,
        length = 30
    )
    private PaymentStatus status = PaymentStatus.UNPAID;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    // ==============================
    // Checkout-time EMI Selection Snapshot
    // ==============================

    @Column(name = "emi_offer_id")
    private Long emiOfferId;

    @Column(name = "emi_selected_installment")
    private Integer emiSelectedInstallment;

    // ==============================
    // Payment Risk Review
    // ==============================

    @Column(
        name = "risk_review_required",
        nullable = false
    )
    private boolean riskReviewRequired = false;

    @Column(name = "risk_level")
    private Integer riskLevel;

    @Column(name = "risk_title", length = 50)
    private String riskTitle;

    @Column(name = "risk_reviewed_at")
    private LocalDateTime riskReviewedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "risk_reviewed_by_user_id")
    private User riskReviewedBy;

    // ==============================
    // Timestamps
    // ==============================

    @CreationTimestamp
    @Column(
        name = "created_at",
        nullable = false,
        updatable = false
    )
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(
        name = "updated_at",
        nullable = false
    )
    private LocalDateTime updatedAt;
}
