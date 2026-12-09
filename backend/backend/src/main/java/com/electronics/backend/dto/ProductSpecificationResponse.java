
package com.electronics.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ProductSpecificationResponse(
    Long id,
    Long productId,
    Long attributeId,
    String attributeName,
    String attributeCode,
    String unit,
    String textValue,
    BigDecimal numberValue,
    Boolean booleanValue,
    Long optionId,
    String optionValue,
    LocalDateTime createdAt,
    LocalDateTime updatedAt
) {}
