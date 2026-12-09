
package com.electronics.backend.dto;

import jakarta.validation.constraints.Positive;

public record PaymentInitiationRequest(
        @Positive(message = "EMI installment must be positive")
        Integer emiSelectedInstallment,

        @Positive(message = "EMI offer ID must be positive")
        Long emiOfferId
) {
    public PaymentInitiationRequest(Integer installment) {
        this(installment, null);
    }
}
