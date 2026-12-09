package com.electronics.backend.entity;

import com.electronics.backend.enums.CustomerVoucherStatus;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "customer_vouchers",
    indexes = {
        @Index(
            name = "idx_customer_vouchers_customer_status",
            columnList = "customer_id, status"
        ),
        @Index(
            name = "idx_customer_vouchers_coupon_status",
            columnList = "coupon_id, status"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class CustomerVoucher {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "coupon_id", nullable = false)
    private Coupon coupon;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private User customer;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private CustomerVoucherStatus status =
            CustomerVoucherStatus.AVAILABLE;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reserved_order_id")
    private Order reservedOrder;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "redeemed_order_id")
    private Order redeemedOrder;

    @CreationTimestamp
    @Column(
        name = "collected_at",
        nullable = false,
        updatable = false
    )
    private LocalDateTime collectedAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}