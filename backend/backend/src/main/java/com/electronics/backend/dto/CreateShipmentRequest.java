
package com.electronics.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record CreateShipmentRequest(

        @NotBlank
        @Size(max = 100)
        String carrierName,

        @NotBlank
        @Size(max = 150)
        String trackingNumber,

        @Size(max = 500)
        String trackingUrl,

        LocalDateTime estimatedDeliveryAt,

        @Size(max = 1000)
        String notes
) {
}
