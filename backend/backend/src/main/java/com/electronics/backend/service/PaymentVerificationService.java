package com.electronics.backend.service;

import tools.jackson.databind.JsonNode;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class PaymentVerificationService {

    private final SslCommerzValidationClient validationClient;
    private final PaymentVerificationTransactionService transactionService;

    public void verify(String tranId, String callbackValId) {

        if (tranId == null || tranId.isBlank()
                || tranId.length() > 100
                || callbackValId == null || callbackValId.isBlank()
                || callbackValId.length() > 50) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid payment verification information"
            );
        }

        // =========================================
        // 1. Validate transaction with SSLCommerz
        // =========================================

        JsonNode response = validationClient.validate(callbackValId);

        if (response == null || response.isNull()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Empty payment validation response"
            );
        }

        String status = response.path("status").asString("").trim();
        String verifiedTranId = response.path("tran_id").asString("").trim();
        String verifiedValId = response.path("val_id").asString("").trim();

        if (!"VALID".equalsIgnoreCase(status)
                && !"VALIDATED".equalsIgnoreCase(status)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "SSLCommerz could not validate this payment"
            );
        }

        if (!tranId.equals(verifiedTranId)
                || !callbackValId.equals(verifiedValId)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Payment transaction verification mismatch"
            );
        }

        // =========================================
        // 2. Validate settlement currency
        // =========================================

        String currency =
                response.path("currency").asString("").trim();

        String currencyType =
                response.path("currency_type").asString("").trim();

        if (!"BDT".equalsIgnoreCase(currency)
                || !"BDT".equalsIgnoreCase(currencyType)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported payment currency"
            );
        }

        // =========================================
        // 3. Validate transaction amounts
        // =========================================

        BigDecimal verifiedAmount =
                parsePositiveAmount(
                        response.path("amount").asString(""),
                        "Invalid verified payment amount"
                );

        BigDecimal verifiedCurrencyAmount =
                parsePositiveAmount(
                        response.path("currency_amount").asString(""),
                        "Invalid verified currency amount"
                );

        // For BDT transactions, original and converted amounts
        // must be identical.
        if (verifiedAmount.compareTo(verifiedCurrencyAmount) != 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Payment currency amount mismatch"
            );
        }

        // =========================================
        // 4. Gateway transaction reference
        // =========================================

        String bankTransactionId =
                response.path("bank_tran_id").asString("").trim();

        // =========================================
        // 5. Payment risk information
        // =========================================

        String riskLevelText =
                response.path("risk_level").asString("").trim();

        Integer riskLevel;

        try {

            riskLevel = Integer.valueOf(riskLevelText);

        } catch (NumberFormatException exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid payment risk information"
            );
        }

        if (riskLevel != 0 && riskLevel != 1) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unrecognized payment risk level"
            );
        }

        String riskTitle =
                response.path("risk_title").asString("");

        // =========================================
        // 6. EMI verification information
        // =========================================

        String emiInstallmentText =
                response.path("emi_instalment").asString("").trim();

        String emiAmountText =
                response.path("emi_amount").asString("").trim();

        String emiDescription =
                response.path("emi_description").asString("");

        String emiIssuer =
                response.path("emi_issuer").asString("");

        String cardIssuer =
                response.path("card_issuer").asString("");

        Integer emiInstalment = null;
        BigDecimal emiAmount = null;

        boolean emiMetadataValid = true;

        // Parse EMI installment.
        if (!emiInstallmentText.isBlank()) {

            try {

                emiInstalment = Integer.valueOf(emiInstallmentText);

                if (emiInstalment < 0) {
                    emiMetadataValid = false;
                }

                // SSLCommerz may return 0 for regular payments.
                if (emiInstalment == 0) {
                    emiInstalment = null;
                }

            } catch (NumberFormatException exception) {

                emiMetadataValid = false;
            }
        }

        // Parse EMI amount.
        if (!emiAmountText.isBlank()) {

            try {

                emiAmount = new BigDecimal(emiAmountText);

                if (emiAmount.compareTo(BigDecimal.ZERO) < 0) {
                    emiMetadataValid = false;
                }

            } catch (NumberFormatException exception) {

                emiMetadataValid = false;
            }
        }

        // =========================================
        // 7. Apply verified payment
        // =========================================

        transactionService.applyVerifiedPayment(
                tranId,
                callbackValId,
                bankTransactionId,
                verifiedAmount,
                currency,
                riskLevel,
                riskTitle,

                emiInstalment,
                emiAmount,
                emiDescription,
                emiIssuer,
                cardIssuer,
                emiMetadataValid
        );
    }

    // =========================================
    // Parse and validate positive amount
    // =========================================

    private BigDecimal parsePositiveAmount(
            String amountText,
            String errorMessage
    ) {

        if (amountText == null || amountText.isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    errorMessage
            );
        }

        try {

            BigDecimal amount = new BigDecimal(amountText.trim());

            if (amount.compareTo(BigDecimal.ZERO) <= 0
                    || amount.scale() > 2
                    || amount.precision() > 10) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        errorMessage
                );
            }

            return amount;

        } catch (NumberFormatException exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    errorMessage
            );
        }
    }
}