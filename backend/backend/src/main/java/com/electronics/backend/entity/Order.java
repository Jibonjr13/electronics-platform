
package com.electronics.backend.entity;

import com.electronics.backend.enums.OrderStatus;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
    name = "orders",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_orders_order_number",
            columnNames = "order_number"
        ),
        @UniqueConstraint(
            name = "uk_orders_checkout_idempotency",
            columnNames = "checkout_idempotency_key"
        )
    },
    indexes = {
        @Index(
            name = "idx_orders_user_created",
            columnList = "user_id, created_at"
        ),
        @Index(
            name = "idx_orders_status_created",
            columnList = "status, created_at"
        ),
        @Index(
            name = "idx_orders_shipping_address",
            columnList = "shipping_address_id"
        ),
        @Index(
            name = "idx_orders_expiration",
            columnList = "status, expires_at"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_number", nullable = false, length = 40)
    private String orderNumber;

    @Column(name = "checkout_idempotency_key", length = 100)
    private String checkoutIdempotencyKey;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shipping_address_id")
    private Address shippingAddress;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "shipping_method_id")
    private ShippingMethod shippingMethod;

    @Column(name = "shipping_method_name", length = 100)
    private String shippingMethodName;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal subtotal;

    @Column(
        name = "shipping_cost",
        nullable = false,
        precision = 12,
        scale = 2
    )
    private BigDecimal shippingCost = BigDecimal.ZERO;

    @Column(
        name = "discount_amount",
        nullable = false,
        precision = 12,
        scale = 2
    )
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(
        name = "total_amount",
        nullable = false,
        precision = 12,
        scale = 2
    )
    private BigDecimal totalAmount;

    @Column(nullable = false, length = 3)
    private String currency = "BDT";

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OrderStatus status = OrderStatus.PENDING;

    @Column(name = "stock_deducted", nullable = false)
    private boolean stockDeducted = false;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    // Shipping address snapshot

    @Column(name = "shipping_full_name", nullable = false, length = 150)
    private String shippingFullName;

    @Column(name = "shipping_phone", nullable = false, length = 20)
    private String shippingPhone;

    @Column(name = "shipping_address_line", nullable = false, length = 255)
    private String shippingAddressLine;

    @Column(name = "shipping_area", length = 100)
    private String shippingArea;

    @Column(name = "shipping_city", nullable = false, length = 100)
    private String shippingCity;

    @Column(name = "shipping_district", nullable = false, length = 100)
    private String shippingDistrict;

    @Column(name = "shipping_division", length = 100)
    private String shippingDivision;

    @Column(name = "shipping_postal_code", length = 20)
    private String shippingPostalCode;

    @Column(name = "shipping_country", nullable = false, length = 100)
    private String shippingCountry;

    @OneToMany(
        mappedBy = "order",
        cascade = {
            CascadeType.PERSIST,
            CascadeType.MERGE
        }
    )
    private List<OrderItem> items = new ArrayList<>();

    @OneToMany(
        mappedBy = "order",
        cascade = {
            CascadeType.PERSIST,
            CascadeType.MERGE
        }
    )
    private List<OrderStatusHistory> statusHistory = new ArrayList<>();

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(
        name = "product_discount_amount",
        nullable = false,
        precision = 12,
        scale = 2
    )
    private BigDecimal productDiscountAmount = BigDecimal.ZERO;

    @Column(
        name = "coupon_discount_amount",
        nullable = false,
        precision = 12,
        scale = 2
    )
    private BigDecimal couponDiscountAmount = BigDecimal.ZERO;
}
