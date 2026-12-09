
package com.electronics.backend.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record RefundRequest(

    @NotNull(message = "Refund amount is required")
    @DecimalMin(
        value = "0.01",
        message = "Refund amount must be greater than zero"
    )
    @Digits(
        integer = 10,
        fraction = 2,
        message = "Invalid refund amount"
    )
    BigDecimal amount,

    @NotBlank(message = "Refund reason is required")
    @Size(
        min = 5,
        max = 250,
        message = "Refund reason must be between 5 and 250 characters"
    )
    String reason

) {}
