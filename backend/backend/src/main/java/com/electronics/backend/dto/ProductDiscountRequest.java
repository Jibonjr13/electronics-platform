package com.electronics.backend.dto;

import com.electronics.backend.enums.DiscountType;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ProductDiscountRequest(

    @NotNull
    @Positive
    Long productId,

    @NotNull
    DiscountType discountType,

    @NotNull
    @DecimalMin(value = "0.01")
    @Digits(integer = 10, fraction = 2)
    BigDecimal discountValue,

    @NotNull
    LocalDateTime startsAt,

    @NotNull
    LocalDateTime endsAt

) {}