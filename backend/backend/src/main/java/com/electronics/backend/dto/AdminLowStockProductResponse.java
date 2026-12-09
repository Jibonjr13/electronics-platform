package com.electronics.backend.dto;

import java.math.BigDecimal;

public record AdminLowStockProductResponse(
        Long productId,
        String productName,
        String sku,
        Integer stockQuantity,
        BigDecimal price
) {
}