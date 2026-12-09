
package com.electronics.backend.dto;

import com.electronics.backend.enums.ShipmentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateShipmentStatusRequest(

        @NotNull
        ShipmentStatus status,

        @NotNull
        @Size(min = 1, max = 500)
        String description,

        @Size(max = 200)
        String location
) {
}
