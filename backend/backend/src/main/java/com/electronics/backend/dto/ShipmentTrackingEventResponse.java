
package com.electronics.backend.dto;

import com.electronics.backend.enums.ShipmentStatus;

import java.time.LocalDateTime;

public record ShipmentTrackingEventResponse(
        Long id,
        ShipmentStatus status,
        String description,
        String location,
        String createdByName,
        LocalDateTime createdAt
) {
}
