
package com.electronics.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Table(
    name = "category_specifications",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_category_specification",
            columnNames = {"category_id", "attribute_id"}
        )
    },
    indexes = {
        @Index(
            name = "idx_category_specifications_attribute",
            columnList = "attribute_id"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class CategorySpecification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attribute_id", nullable = false)
    private SpecificationAttribute attribute;

    @Column(name = "is_required", nullable = false)
    private boolean isRequired = false;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder = 0;
}
