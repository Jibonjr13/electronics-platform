
package com.electronics.backend.dto;

import com.electronics.backend.enums.ShipmentStatus;

import java.time.LocalDateTime;
import java.util.List;

public record ShipmentResponse(
        Long id,
        Long orderId,
        String orderNumber,
        String carrierName,
        String trackingNumber,
        String trackingUrl,
        ShipmentStatus status,
        LocalDateTime estimatedDeliveryAt,
        LocalDateTime deliveredAt,
        String notes,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<ShipmentTrackingEventResponse> trackingHistory
) {
}
