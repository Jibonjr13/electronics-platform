package com.electronics.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record WishlistResponse(
        Long id,
        Long productId,
        String productName,
        String slug,
        String sku,
        BigDecimal price,
        Integer stockQuantity,
        String imageUrl,
        String brandName,
        boolean isActive,
        LocalDateTime addedAt
) {}