
package com.electronics.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ShippingMethodResponse(
        Long id,
        String name,
        String description,
        BigDecimal deliveryCharge,
        Integer estimatedMinDays,
        Integer estimatedMaxDays,
        boolean active,
        boolean defaultMethod,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
