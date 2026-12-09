package com.electronics.backend.dto;

import com.electronics.backend.enums.ProductPriceStatus;
import java.math.BigDecimal;

public record CartItemResponse(
        Long id,
        Long productId,
        String productName,
        String sku,
        BigDecimal price,
        ProductPriceStatus priceStatus,
        Integer quantity,
        BigDecimal lineTotal,
        Integer availableStock,
        String imageUrl,
        BigDecimal originalPrice,
        BigDecimal discountAmount,
        BigDecimal discountPercentage,
        boolean discountActive,
        boolean flashSaleActive,
        Integer flashSaleRemainingQuantity
) {}
