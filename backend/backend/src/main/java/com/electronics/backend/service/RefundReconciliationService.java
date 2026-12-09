
package com.electronics.backend.service;

import com.electronics.backend.entity.PaymentTransaction;
import com.electronics.backend.enums.PaymentTransactionStatus;
import com.electronics.backend.enums.PaymentTransactionType;
import com.electronics.backend.repository.PaymentTransactionRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import org.springframework.web.client.RestClientException;

import tools.jackson.databind.JsonNode;

@Service
@RequiredArgsConstructor
public class RefundReconciliationService {

    private final PaymentTransactionRepository transactionRepository;
    private final SslCommerzRefundClient refundClient;
    private final RefundFinalizationService finalizationService;

    public void reconcile(String refundTranId) {

        // 1. Find refund transaction.
        PaymentTransaction transaction = transactionRepository
                .findByTranId(refundTranId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Refund transaction not found"
                ));

        if (transaction.getTransactionType()
                != PaymentTransactionType.REFUND) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Transaction is not a refund"
            );
        }

        // 2. Terminal transactions do not need reconciliation.
        if (transaction.getStatus() == PaymentTransactionStatus.SUCCESS
                || transaction.getStatus() == PaymentTransactionStatus.FAILED
                || transaction.getStatus() == PaymentTransactionStatus.CANCELLED) {
            return;
        }

        // 3. Refund reference is mandatory.
        String refundRefId = transaction.getRefundRefId();

        if (refundRefId == null || refundRefId.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Refund reference is unavailable; manual investigation is required"
            );
        }

        // 4. Query gateway.
        JsonNode response;

        try {
            response = refundClient.queryRefundStatus(refundRefId);

        } catch (RestClientException ex) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Could not retrieve refund status"
            );
        }

        if (response == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "SSLCommerz returned an empty refund status"
            );
        }

        // 5. Extract response fields.
        String apiConnect = getString(response, "APIConnect");
        String gatewayStatus = getString(response, "status");
        String responseRefundRefId = getString(response, "refund_ref_id");
        String responseBankTranId = getString(response, "bank_tran_id");

        // 6. Finalization service verifies all references.
        finalizationService.applyGatewayStatus(
                refundTranId,
                apiConnect,
                responseRefundRefId,
                responseBankTranId,
                gatewayStatus,
                response.toString()
        );
    }

    private String getString(JsonNode node, String field) {

        if (!node.has(field) || node.get(field).isNull()) {
            return "";
        }

        return node.get(field).asString("");
    }
}
