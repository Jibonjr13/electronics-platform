package com.electronics.backend.dto;

import com.electronics.backend.enums.CustomerVoucherStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CustomerVoucherResponse(

        Long voucherId,

        Long couponId,

        String code,

        String name,

        String description,

        String discountType,

        BigDecimal discountValue,

        BigDecimal maxDiscountAmount,

        BigDecimal minOrderAmount,

        CustomerVoucherStatus status,

        LocalDateTime couponStartsAt,

        LocalDateTime couponEndsAt,

        LocalDateTime collectedAt

) {
}