
package com.electronics.backend.service;

import com.electronics.backend.dto.RefundRequest;
import com.electronics.backend.dto.RefundResponse;
import com.electronics.backend.entity.PaymentTransaction;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.JsonNode;

@Service
@RequiredArgsConstructor
public class RefundService {

    private final RefundPreparationService preparationService;
    private final SslCommerzRefundClient refundClient;
    private final RefundTransactionUpdateService updateService;

    public RefundResponse requestRefund(
            Long orderId,
            RefundRequest request,
            String idempotencyKey) {

        var prepared = preparationService.prepare(
                orderId,
                request.amount(),
                request.reason(),
                idempotencyKey
        );

        // Same idempotency key: never initiate again.
        if (prepared.alreadyExists()) {
            return new RefundResponse(
                    prepared.transactionId(),
                    prepared.orderNumber(),
                    prepared.refundTranId(),
                    prepared.refundRefId(),
                    prepared.amount(),
                    prepared.currency(),
                    prepared.status(),
                    prepared.createdAt()
            );
        }

        JsonNode response;

        try {
            response = refundClient.initiateRefund(
                    prepared.bankTranId(),
                    prepared.refundTranId(),
                    prepared.amount(),
                    prepared.reason()
            );

        } catch (RestClientException ex) {

            // Gateway outcome is unknown.
            // Keep transaction INITIATED for investigation.
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Refund outcome is unknown. Reconciliation is required."
            );
        }

        if (response == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "SSLCommerz returned an empty response"
            );
        }

        String apiConnect = getString(response, "APIConnect");
        String gatewayStatus = getString(response, "status");
        String refundRefId = getString(response, "refund_ref_id");
        String responseBankTranId = getString(response, "bank_tran_id");
        String errorReason = getString(response, "errorReason");

        // Verify the original bank transaction reference.
        if ("DONE".equalsIgnoreCase(apiConnect)
                && (prepared.bankTranId() == null
                || !prepared.bankTranId().equals(responseBankTranId))) {

            // Preserve the raw response but do not accept
            // an unverified refund reference or status.
            updateService.recordInitiationResponse(
                    prepared.refundTranId(),
                    "",
                    gatewayStatus,
                    "",
                    response.toString(),
                    "Original bank transaction reference mismatch"
            );

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Refund gateway transaction verification failed"
            );
        }

        PaymentTransaction transaction =
                updateService.recordInitiationResponse(
                        prepared.refundTranId(),
                        apiConnect,
                        gatewayStatus,
                        refundRefId,
                        response.toString(),
                        errorReason
                );

        return new RefundResponse(
                transaction.getId(),
                prepared.orderNumber(),
                transaction.getTranId(),
                transaction.getRefundRefId(),
                transaction.getAmount(),
                transaction.getCurrency(),
                transaction.getStatus(),
                transaction.getCreatedAt()
        );
    }

    private String getString(JsonNode node, String field) {
        if (!node.has(field) || node.get(field).isNull()) {
            return "";
        }

        return node.get(field).asString("");
    }
}
