package com.electronics.backend.dto;

import com.electronics.backend.enums.CouponStatus;

import jakarta.validation.constraints.NotNull;

public record CouponStatusUpdateRequest(

    @NotNull(message = "Coupon status is required")
    CouponStatus status

) {}