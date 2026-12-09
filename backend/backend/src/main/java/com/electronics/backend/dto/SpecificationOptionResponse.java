
package com.electronics.backend.dto;

public record SpecificationOptionResponse(
    Long id,
    Long attributeId,
    String attributeName,
    String value,
    Integer sortOrder
) {}
