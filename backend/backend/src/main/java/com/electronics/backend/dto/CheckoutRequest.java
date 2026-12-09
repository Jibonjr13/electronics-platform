package com.electronics.backend.dto;

import com.electronics.backend.enums.PaymentMethod;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record CheckoutRequest(
    @NotNull(message = "Shipping address is required")
    @Positive(message = "Invalid address ID")
    Long addressId,
    @NotNull(message = "Payment method is required")
    PaymentMethod paymentMethod,
    @Positive(message = "Invalid shipping method ID")
    Long shippingMethodId,
    @Size(max = 60, message = "Coupon code is too long")
    String couponCode,
    @Positive(message = "Invalid voucher ID")
    Long voucherId,
    @Positive(message = "Invalid EMI offer ID")
    Long emiOfferId,
    @Positive(message = "Invalid EMI installment")
    Integer emiSelectedInstallment
) {
    public CheckoutRequest(Long addressId, PaymentMethod paymentMethod) {
        this(addressId, paymentMethod, null, null, null, null, null);
    }
    public CheckoutRequest(Long addressId, PaymentMethod paymentMethod, Long shippingMethodId) {
        this(addressId, paymentMethod, shippingMethodId, null, null, null, null);
    }
}
