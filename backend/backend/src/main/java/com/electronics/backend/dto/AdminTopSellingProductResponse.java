package com.electronics.backend.dto;

public record AdminTopSellingProductResponse(
        Long productId,
        String productName,
        String sku,
        Long totalQuantitySold
) {
}