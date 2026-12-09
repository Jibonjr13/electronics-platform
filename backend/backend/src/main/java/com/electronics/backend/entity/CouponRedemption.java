package com.electronics.backend.entity;

import com.electronics.backend.enums.CouponRedemptionStatus;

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
    name = "coupon_redemptions",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_coupon_redemptions_order",
            columnNames = "order_id"
        )
    },
    indexes = {
        @Index(
            name = "idx_coupon_redemptions_coupon_status",
            columnList = "coupon_id, status"
        ),
        @Index(
            name = "idx_coupon_redemptions_customer_coupon_status",
            columnList = "customer_id, coupon_id, status"
        ),
        @Index(
            name = "idx_coupon_redemptions_wallet_voucher",
            columnList = "wallet_voucher_id"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class CouponRedemption {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "coupon_id", nullable = false)
    private Coupon coupon;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private User customer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "order_id", nullable = false)
    private Order order;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "wallet_voucher_id")
    private CustomerVoucher walletVoucher;

    @Column(
        name = "coupon_code_snapshot",
        nullable = false,
        length = 60,
        columnDefinition = "VARCHAR(60)"
    )
    private String couponCodeSnapshot;

    @Column(
        name = "discount_amount",
        nullable = false,
        precision = 12,
        scale = 2
    )
    private BigDecimal discountAmount;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CouponRedemptionStatus status =
            CouponRedemptionStatus.RESERVED;

    @CreationTimestamp
    @Column(
        name = "reserved_at",
        nullable = false,
        updatable = false
    )
    private LocalDateTime reservedAt;

    @Column(name = "redeemed_at")
    private LocalDateTime redeemedAt;

    @Column(name = "released_at")
    private LocalDateTime releasedAt;

    @Column(name = "restored_at")
    private LocalDateTime restoredAt;

    @Column(name = "restoration_reason", length = 500)
    private String restorationReason;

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
}