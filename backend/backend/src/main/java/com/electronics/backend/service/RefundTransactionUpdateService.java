
package com.electronics.backend.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.electronics.backend.entity.PaymentTransaction;
import com.electronics.backend.enums.PaymentTransactionStatus;
import com.electronics.backend.enums.PaymentTransactionType;
import com.electronics.backend.repository.PaymentTransactionRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RefundTransactionUpdateService {

    private final PaymentTransactionRepository transactionRepository;

    @Transactional
    public PaymentTransaction recordInitiationResponse(
            String refundTranId,
            String apiConnect,
            String gatewayStatus,
            String refundRefId,
            String gatewayResponse,
            String errorReason) {

        PaymentTransaction transaction =
                transactionRepository.findByTranIdForUpdate(refundTranId)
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

        // Never overwrite a terminal transaction.
        if (transaction.getStatus() == PaymentTransactionStatus.SUCCESS
                || transaction.getStatus() == PaymentTransactionStatus.FAILED
                || transaction.getStatus() == PaymentTransactionStatus.CANCELLED) {

            return transaction;
        }

        // Store gateway response for audit and reconciliation.
        transaction.setGatewayResponse(
                limit(gatewayResponse, 10000)
        );

        // An unclear connection result is not a definitive failure.
        if (!"DONE".equalsIgnoreCase(apiConnect)) {
            return transactionRepository.save(transaction);
        }

        if ("failed".equalsIgnoreCase(gatewayStatus)) {

            transaction.setStatus(
                    PaymentTransactionStatus.FAILED
            );

            transaction.setFailureReason(
                    limit(errorReason, 500)
            );

            return transactionRepository.save(transaction);
        }

        if ("success".equalsIgnoreCase(gatewayStatus)
                || "processing".equalsIgnoreCase(gatewayStatus)) {

            if (refundRefId == null || refundRefId.isBlank()
                    || refundRefId.length() > 100) {

                // Gateway accepted or is processing the request,
                // but reference is missing. Keep it unresolved.
                return transactionRepository.save(transaction);
            }

            if (transaction.getRefundRefId() != null
                    && !transaction.getRefundRefId().equals(refundRefId)) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Refund reference mismatch"
                );
            }

            transaction.setRefundRefId(refundRefId);
            transaction.setStatus(
                    PaymentTransactionStatus.PENDING
            );

            return transactionRepository.save(transaction);
        }

        // Unknown gateway status: retain INITIATED.
        return transactionRepository.save(transaction);
    }

    private String limit(String value, int maxLength) {

        if (value == null) {
            return null;
        }

        return value.length() > maxLength
                ? value.substring(0, maxLength)
                : value;
    }
}
