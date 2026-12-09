
package com.electronics.backend.dto;

import com.electronics.backend.enums.OrderStatus;
import com.electronics.backend.enums.PaymentMethod;
import com.electronics.backend.enums.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CheckoutResponse(

    Long orderId,

    String orderNumber,

    OrderStatus status,

    BigDecimal subtotal,

    BigDecimal shippingCost,

    BigDecimal discountAmount,

    BigDecimal productDiscountAmount,

    BigDecimal couponDiscountAmount,

    BigDecimal totalAmount,

    String currency,

    PaymentMethod paymentMethod,

    PaymentStatus paymentStatus,

    LocalDateTime expiresAt,

    LocalDateTime createdAt,

    Long emiOfferId,

    Integer emiSelectedInstallment

) {}
