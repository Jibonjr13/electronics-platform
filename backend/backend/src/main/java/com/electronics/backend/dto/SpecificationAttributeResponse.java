
package com.electronics.backend.dto;

import com.electronics.backend.enums.SpecificationDataType;

import java.time.LocalDateTime;

public record SpecificationAttributeResponse(
    Long id,
    String name,
    String code,
    SpecificationDataType dataType,
    String unit,
    boolean isFilterable,
    boolean isComparable,
    boolean isActive,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {}
