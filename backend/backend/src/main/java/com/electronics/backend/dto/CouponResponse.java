package com.electronics.backend.dto;

import com.electronics.backend.enums.CouponStatus;
import com.electronics.backend.enums.DiscountType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CouponResponse(

    Long id,

    String code,
    String name,
    String description,

    DiscountType discountType,
    BigDecimal discountValue,
    BigDecimal maxDiscountAmount,
    BigDecimal minOrderAmount,

    Long usageLimit,
    Integer perCustomerLimit,

    Long reservedUsageCount,
    Long redeemedUsageCount,

    boolean allowProductDiscounts,
    boolean collectible,
    boolean allowWalletRestoration,

    LocalDateTime startsAt,
    LocalDateTime endsAt,

    CouponStatus status,
    boolean currentlyActive,

    CouponRuleRequest rules,

    LocalDateTime createdAt,
    LocalDateTime updatedAt

) {}