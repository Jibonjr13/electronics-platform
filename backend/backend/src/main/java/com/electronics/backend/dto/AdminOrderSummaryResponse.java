package com.electronics.backend.dto;

import com.electronics.backend.enums.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AdminOrderSummaryResponse(
    Long id,
    String orderNumber,
    String customerName,
    String customerEmail,
    OrderStatus status,
    BigDecimal totalAmount,
    String currency,
    LocalDateTime createdAt
) {}