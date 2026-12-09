package com.electronics.backend.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@ConfigurationProperties(prefix = "payment.sslcommerz")
public record SslCommerzProperties(
        String apiBaseUrl,
        String storeId,
        String storePassword,
        String backendPublicUrl,

        boolean emiEnabled,
        BigDecimal emiMinimumAmount,
        int emiMaxInstallmentOption,
        List<Integer> emiAllowedInstallments,
        boolean emiAllowOnly
) {

    public SslCommerzProperties {

        emiMinimumAmount = emiMinimumAmount != null
                ? emiMinimumAmount
                : BigDecimal.ZERO;

        emiAllowedInstallments = emiAllowedInstallments != null
                ? List.copyOf(emiAllowedInstallments)
                : List.of();

        validateEmiConfiguration(
                emiEnabled,
                emiMinimumAmount,
                emiMaxInstallmentOption,
                emiAllowedInstallments,
                emiAllowOnly
        );
    }

    private static void validateEmiConfiguration(
            boolean emiEnabled,
            BigDecimal minimumAmount,
            int maxInstallmentOption,
            List<Integer> allowedInstallments,
            boolean emiAllowOnly
    ) {

        if (minimumAmount.signum() < 0) {
            throw new IllegalArgumentException(
                    "EMI minimum amount cannot be negative"
            );
        }

        if (maxInstallmentOption < 0) {
            throw new IllegalArgumentException(
                    "EMI maximum installment option cannot be negative"
            );
        }

        if (emiAllowOnly && !emiEnabled) {
            throw new IllegalArgumentException(
                    "EMI-only mode requires EMI to be enabled"
            );
        }

        Set<Integer> uniqueInstallments = new HashSet<>();

        for (Integer installment : allowedInstallments) {

            if (installment == null || installment <= 0) {
                throw new IllegalArgumentException(
                        "EMI installments must be positive"
                );
            }

            if (!uniqueInstallments.add(installment)) {
                throw new IllegalArgumentException(
                        "Duplicate EMI installment: " + installment
                );
            }

            if (maxInstallmentOption > 0
                    && installment > maxInstallmentOption) {

                throw new IllegalArgumentException(
                        "Allowed EMI installment cannot exceed maximum option"
                );
            }
        }

        if (emiEnabled) {

            if (minimumAmount.signum() <= 0) {
                throw new IllegalArgumentException(
                        "EMI minimum amount must be greater than zero"
                );
            }

            if (maxInstallmentOption <= 0) {
                throw new IllegalArgumentException(
                        "EMI maximum installment option must be positive"
                );
            }

            if (allowedInstallments.isEmpty()) {
                throw new IllegalArgumentException(
                        "At least one EMI installment must be configured"
                );
            }
        }
    }
}