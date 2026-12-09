package com.electronics.backend.entity;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "coupon_categories",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_coupon_categories_coupon_category",
            columnNames = {"coupon_id", "category_id"}
        )
    },
    indexes = {
        @Index(
            name = "idx_coupon_categories_category",
            columnList = "category_id"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class CouponCategoryRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "coupon_id", nullable = false)
    private Coupon coupon;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @Column(name = "is_excluded", nullable = false)
    private boolean excluded = false;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;


}
