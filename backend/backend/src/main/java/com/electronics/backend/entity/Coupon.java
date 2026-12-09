package com.electronics.backend.entity;

import com.electronics.backend.enums.DiscountType;
import com.electronics.backend.enums.CouponStatus;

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
    name = "coupons",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_coupons_code",
            columnNames = "code"
        )
    },
    indexes = {
        @Index(
            name = "idx_coupons_status_dates",
            columnList = "status, starts_at, ends_at"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class Coupon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(
        name = "code",
        nullable = false,
        unique = true,
        length = 60,
        columnDefinition = "VARCHAR(60)"
    )
    private String code;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(length = 1000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "discount_type", nullable = false, length = 20)
    private DiscountType discountType;

    @Column(
        name = "discount_value",
        nullable = false,
        precision = 12,
        scale = 2
    )
    private BigDecimal discountValue;

    @Column(
        name = "max_discount_amount",
        precision = 12,
        scale = 2
    )
    private BigDecimal maxDiscountAmount;

    @Column(
        name = "min_order_amount",
        nullable = false,
        precision = 12,
        scale = 2
    )
    private BigDecimal minOrderAmount = BigDecimal.ZERO;

    @Column(name = "usage_limit")
    private Long usageLimit;

    @Column(name = "per_customer_limit")
    private Integer perCustomerLimit;

    @Column(
        name = "reserved_usage_count",
        nullable = false
    )
    private Long reservedUsageCount = 0L;

    @Column(
        name = "redeemed_usage_count",
        nullable = false
    )
    private Long redeemedUsageCount = 0L;

    @Column(
        name = "allow_product_discounts",
        nullable = false
    )
    private boolean allowProductDiscounts = false;

    @Column(
        name = "is_collectible",
        nullable = false
    )
    private boolean collectible = false;

    @Column(
        name = "allow_wallet_restoration",
        nullable = false
    )
    private boolean allowWalletRestoration = false;

    @Column(name = "starts_at", nullable = false)
    private LocalDateTime startsAt;

    @Column(name = "ends_at", nullable = false)
    private LocalDateTime endsAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CouponStatus status = CouponStatus.ACTIVE;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by")
    private User updatedBy;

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