
package com.electronics.backend.dto;

import com.electronics.backend.enums.OrderActorType;
import com.electronics.backend.enums.OrderStatus;
import com.electronics.backend.enums.PaymentMethod;
import com.electronics.backend.enums.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record CustomerOrderDetailsResponse(
        Long id,
        String orderNumber,
        OrderStatus status,
        BigDecimal subtotal,
        BigDecimal shippingCost,
        BigDecimal discountAmount,
        BigDecimal productDiscountAmount,
        BigDecimal couponDiscountAmount,
        BigDecimal totalAmount,
        String currency,
        String shippingMethodName,
        ShippingAddress shippingAddress,
        PaymentDetails payment,
        List<ItemDetails> items,
        List<StatusHistory> statusHistory,
        boolean canCancel,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    public record ShippingAddress(
            String fullName,
            String phone,
            String addressLine,
            String area,
            String city,
            String district,
            String division,
            String postalCode,
            String country
    ) {}

    public record PaymentDetails(
            PaymentMethod method,
            String gateway,
            PaymentStatus status,
            BigDecimal amount,
            BigDecimal amountPaid,
            BigDecimal amountRefunded,
            String currency,
            LocalDateTime paidAt
    ) {}

    public record ItemDetails(
                Long productId,
                Long orderItemId,
                String productName,
                String sku,
                String productImageUrl,
                BigDecimal unitPrice,
                Integer quantity,
                BigDecimal lineTotal,
                BigDecimal productDiscountAmount,
                BigDecimal couponDiscountAmount,
                BigDecimal netLineTotal
     ) {}

    public record StatusHistory(
            OrderStatus previousStatus,
            OrderStatus newStatus,
            OrderActorType actorType,
            String reason,
            LocalDateTime createdAt
    ) {}
}
