package com.electronics.backend.entity;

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
    name = "product_specifications",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_product_specification",
            columnNames = {"product_id", "attribute_id"}
        )
    },
    indexes = {
        @Index(
            name = "idx_product_specifications_attribute",
            columnList = "attribute_id"
        ),
        @Index(
            name = "idx_product_specifications_number",
            columnList = "attribute_id, number_value"
        ),
        @Index(
            name = "idx_product_specifications_option",
            columnList = "attribute_id, option_id"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class ProductSpecification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attribute_id", nullable = false)
    private SpecificationAttribute attribute;

    @Column(name = "text_value", length = 1000)
    private String textValue;

    @Column(name = "number_value", precision = 18, scale = 4)
    private BigDecimal numberValue;

    @Column(name = "boolean_value")
    private Boolean booleanValue;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "option_id")
    private SpecificationOption option;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}