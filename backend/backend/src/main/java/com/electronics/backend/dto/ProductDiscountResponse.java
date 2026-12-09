package com.electronics.backend.dto;

import com.electronics.backend.enums.DiscountStatus;
import com.electronics.backend.enums.DiscountType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ProductDiscountResponse(

    Long id,
    Long productId,
    String productName,
    String productSku,

    DiscountType discountType,
    BigDecimal discountValue,

    BigDecimal originalPrice,
    BigDecimal discountAmount,
    BigDecimal discountedPrice,
    BigDecimal discountPercentage,

    LocalDateTime startsAt,
    LocalDateTime endsAt,

    DiscountStatus status,
    boolean currentlyActive,

    LocalDateTime createdAt,
    LocalDateTime updatedAt

) {}