
package com.electronics.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import com.electronics.backend.enums.SpecificationDataType;

import java.time.LocalDateTime;

@Entity
@Table(name = "specification_attributes")
@Getter
@Setter
@NoArgsConstructor
public class SpecificationAttribute {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, unique = true, length = 120)
    private String code;

    @Enumerated(EnumType.STRING)
    @Column(name = "data_type", nullable = false, length = 20)
    private SpecificationDataType dataType;

    @Column(length = 30)
    private String unit;

    @Column(name = "is_filterable", nullable = false)
    private boolean isFilterable = false;

    @Column(name = "is_comparable", nullable = false)
    private boolean isComparable = true;

    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
