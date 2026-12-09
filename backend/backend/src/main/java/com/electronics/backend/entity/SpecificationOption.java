
package com.electronics.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

@Entity
@Table(
    name = "specification_options",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_specification_option_value",
            columnNames = {"attribute_id", "value"}
        ),
        @UniqueConstraint(
            name = "uk_specification_option_attribute",
            columnNames = {"id", "attribute_id"}
        )
    },
    indexes = {
        @Index(
            name = "idx_specification_options_attribute",
            columnList = "attribute_id"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class SpecificationOption {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attribute_id", nullable = false)
    private SpecificationAttribute attribute;

    @Column(nullable = false, length = 150)
    private String value;

    @Column(name = "sort_order", nullable = false)
    private Integer sortOrder = 0;
}
