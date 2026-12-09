package com.electronics.backend.entity;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "coupon_products",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_coupon_products_coupon_product",
            columnNames = {"coupon_id", "product_id"}
        )
    },
    indexes = {
        @Index(
            name = "idx_coupon_products_product",
            columnList = "product_id"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class CouponProductRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "coupon_id", nullable = false)
    private Coupon coupon;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(name = "is_excluded", nullable = false)
    private boolean excluded = false;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;


}
