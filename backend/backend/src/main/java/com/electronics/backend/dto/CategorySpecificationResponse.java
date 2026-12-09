
package com.electronics.backend.dto;

public record CategorySpecificationResponse(
    Long id,
    Long categoryId,
    String categoryName,
    Long attributeId,
    String attributeName,
    String attributeCode,
    boolean isRequired,
    Integer sortOrder
) {}
