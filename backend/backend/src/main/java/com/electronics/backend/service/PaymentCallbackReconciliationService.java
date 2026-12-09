
package com.electronics.backend.service;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;

import tools.jackson.databind.JsonNode;

@Service
@RequiredArgsConstructor
public class PaymentCallbackReconciliationService {

    private final SslCommerzTransactionQueryClient queryClient;
    private final PaymentVerificationService verificationService;
    private final PaymentInitiationTransactionService initiationTransactionService;

    public void reconcile(String tranId) {

        // 1. Ask SSLCommerz for the actual transaction status.
        JsonNode response = queryClient.queryByTransactionId(tranId);

        // 2. API connection must be successful.
        if (!"DONE".equalsIgnoreCase(
                response.path("APIConnect").asString(""))) {
            return;
        }

        JsonNode elements = response.path("element");

        if (!elements.isArray()) {
            return;
        }

        JsonNode successfulTransaction = null;
        JsonNode pendingTransaction = null;
        JsonNode failedTransaction = null;

        // 3. Find records belonging to our exact transaction ID.
        for (JsonNode element : elements) {

            String returnedTranId =
                    element.path("tran_id").asString("");

            if (!tranId.equals(returnedTranId)) {
                continue;
            }

            String status =
                    element.path("status").asString("");

            if ("VALID".equalsIgnoreCase(status)
                    || "VALIDATED".equalsIgnoreCase(status)) {

                successfulTransaction = element;
                break;
            }

            if ("PENDING".equalsIgnoreCase(status)) {
                pendingTransaction = element;
            } else if ("FAILED".equalsIgnoreCase(status)) {
                failedTransaction = element;
            }
        }

        // 4. Success always takes priority.
        if (successfulTransaction != null) {

            String valId =
                    successfulTransaction.path("val_id").asString("");

            if (!valId.isBlank()) {
                // Full Validation API verification is still mandatory.
                verificationService.verify(tranId, valId);
            }

            return;
        }

        // 5. Never mark a transaction failed while gateway says pending.
        if (pendingTransaction != null) {
            return;
        }

        // 6. Only a gateway-confirmed FAILED status can mark it failed.
        if (failedTransaction != null) {

            String failureReason =
                    failedTransaction.path("error").asString("");

            if (failureReason.isBlank()) {
                failureReason = "SSLCommerz confirmed payment failure";
            }

            initiationTransactionService.markFailed(
                    tranId,
                    failureReason
            );
        }

        // 7. Unknown statuses, missing records, and CANCELLED-like
        // undocumented statuses do not change payment state.
    }
}
