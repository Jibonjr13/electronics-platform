package com.electronics.backend.dto;

import com.electronics.backend.enums.OrderStatus;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AdminOrderStatusUpdateRequest(

    @NotNull(message = "Order status is required")
    OrderStatus status,

    @Size(max = 500, message = "Reason cannot exceed 500 characters")
    String reason

) {}