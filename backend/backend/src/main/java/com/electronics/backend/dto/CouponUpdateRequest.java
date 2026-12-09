package com.electronics.backend.dto;

import com.electronics.backend.enums.DiscountType;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CouponUpdateRequest(

    @NotBlank(message = "Coupon name is required")
    @Size(max = 150)
    String name,

    @Size(max = 1000)
    String description,

    @NotNull
    DiscountType discountType,

    @NotNull
    @DecimalMin("0.01")
    @Digits(integer = 10, fraction = 2)
    BigDecimal discountValue,

    @DecimalMin("0.01")
    @Digits(integer = 10, fraction = 2)
    BigDecimal maxDiscountAmount,

    @NotNull
    @DecimalMin("0.00")
    @Digits(integer = 10, fraction = 2)
    BigDecimal minOrderAmount,

    @Positive
    Long usageLimit,

    @Positive
    Integer perCustomerLimit,

    boolean allowProductDiscounts,

    boolean collectible,

    boolean allowWalletRestoration,

    @NotNull
    LocalDateTime startsAt,

    @NotNull
    LocalDateTime endsAt,

    @NotNull
    @Valid
    CouponRuleRequest rules

) {

    @AssertTrue(message = "Coupon end date must be after start date")
    public boolean hasValidDateRange() {
        return startsAt != null
            && endsAt != null
            && startsAt.isBefore(endsAt);
    }

    @AssertTrue(
        message = "Percentage discount cannot exceed 100"
    )
    public boolean hasValidPercentage() {
        return discountType != DiscountType.PERCENTAGE
            || discountValue == null
            || discountValue.compareTo(
                new BigDecimal("100")
            ) <= 0;
    }

    @AssertTrue(
        message = "Maximum discount is only allowed for percentage coupons"
    )
    public boolean hasValidMaximumDiscount() {
        return discountType != DiscountType.FIXED_AMOUNT
            || maxDiscountAmount == null;
    }

    @AssertTrue(
        message = "Wallet restoration requires a collectible coupon"
    )
    public boolean hasValidWalletConfiguration() {
        return !allowWalletRestoration || collectible;
    }
}