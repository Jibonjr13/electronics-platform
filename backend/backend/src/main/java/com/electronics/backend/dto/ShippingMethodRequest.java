
package com.electronics.backend.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record ShippingMethodRequest(

        @NotBlank
        @Size(max = 100)
        String name,

        @Size(max = 500)
        String description,

        @NotNull
        @DecimalMin("0.00")
        BigDecimal deliveryCharge,

        @NotNull
        @Min(1)
        Integer estimatedMinDays,

        @NotNull
        @Min(1)
        Integer estimatedMaxDays,

        @NotNull
        Boolean active,

        @NotNull
        Boolean defaultMethod
) {
}
