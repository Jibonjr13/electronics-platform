
package com.electronics.backend.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.electronics.backend.entity.Order;
import com.electronics.backend.entity.Payment;
import com.electronics.backend.entity.PaymentTransaction;
import com.electronics.backend.enums.OrderStatus;
import com.electronics.backend.enums.PaymentStatus;
import com.electronics.backend.enums.PaymentTransactionStatus;
import com.electronics.backend.enums.PaymentTransactionType;
import com.electronics.backend.repository.OrderRepository;
import com.electronics.backend.repository.PaymentRepository;
import com.electronics.backend.repository.PaymentTransactionRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RefundPreparationService {

    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentTransactionRepository transactionRepository;

    @Transactional
    public PreparedRefund prepare(
            Long orderId,
            BigDecimal requestedAmount,
            String reason,
            String idempotencyKey) {

        // 1. Validate request
        validateInput(requestedAmount, reason, idempotencyKey);

        // 2. Lock Order first
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found"
                ));

        // 3. Lock Payment second
        Payment payment = paymentRepository.findByOrderIdForUpdate(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Payment not found"
                ));

        // 4. Idempotency check
        var existing = transactionRepository
                .findByIdempotencyKey(idempotencyKey);

        if (existing.isPresent()) {

            PaymentTransaction transaction = existing.get();

            // Same key must belong to the same refund request.
            if (!transaction.getPayment().getId().equals(payment.getId())
                    || transaction.getTransactionType()
                            != PaymentTransactionType.REFUND
                    || transaction.getAmount() == null
                    || transaction.getAmount().compareTo(requestedAmount) != 0
                    || !reason.equals(transaction.getRefundReason())) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Idempotency key was already used with different request data"
                );
            }

            return new PreparedRefund(
                    transaction.getId(),
                    order.getOrderNumber(),
                    transaction.getTranId(),
                    transaction.getRefundRefId(),
                    transaction.getAmount(),
                    transaction.getCurrency(),
                    transaction.getStatus(),
                    transaction.getCreatedAt(),
                    null,
                    transaction.getRefundReason(),
                    true
            );
        }

        // 5. Check order eligibility
        if (order.getStatus() == OrderStatus.CANCELLED
                || order.getStatus() == OrderStatus.PENDING) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Order is not eligible for refund"
            );
        }

        // 6. Check payment eligibility
        if (payment.getStatus() != PaymentStatus.PAID
                && payment.getStatus() != PaymentStatus.PARTIALLY_REFUNDED) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Payment is not eligible for refund"
            );
        }

        if (payment.isRiskReviewRequired()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Payment requires manual risk review"
            );
        }

        if (!"SSLCOMMERZ".equals(payment.getGateway())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Unsupported refund gateway"
            );
        }

        if (payment.getAmountPaid() == null
                || payment.getAmountRefunded() == null) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Payment amount information is incomplete"
            );
        }

        // 7. Find the original successful payment transaction
        List<PaymentTransaction> paymentTransactions =
                transactionRepository
                        .findAllByPaymentIdAndTransactionTypeOrderByCreatedAtDesc(
                                payment.getId(),
                                PaymentTransactionType.PAYMENT
                        );

        List<PaymentTransaction> successfulPayments =
                paymentTransactions.stream()
                        .filter(transaction ->
                                transaction.getStatus()
                                        == PaymentTransactionStatus.SUCCESS)
                        .toList();

        if (successfulPayments.size() != 1) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Payment transaction requires manual investigation"
            );
        }

        PaymentTransaction originalPayment =
                successfulPayments.get(0);

        if (originalPayment.getGatewayReference() == null
                || originalPayment.getGatewayReference().isBlank()) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Original gateway transaction reference is missing"
            );
        }

        // 8. Block unresolved refund requests
        boolean unresolvedRefund =
                transactionRepository
                        .existsByPayment_IdAndTransactionTypeAndStatusAndRefundRefIdIsNull(
                                payment.getId(),
                                PaymentTransactionType.REFUND,
                                PaymentTransactionStatus.INITIATED
                        );

        if (unresolvedRefund) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "An unresolved refund requires manual investigation"
            );
        }

        // 9. Calculate reserved refund amount
        List<PaymentTransaction> refunds =
                transactionRepository
                        .findAllByPaymentIdAndTransactionTypeOrderByCreatedAtDesc(
                                payment.getId(),
                                PaymentTransactionType.REFUND
                        );

        BigDecimal reservedAmount = refunds.stream()
                .filter(transaction ->
                        transaction.getStatus()
                                == PaymentTransactionStatus.INITIATED
                        || transaction.getStatus()
                                == PaymentTransactionStatus.PENDING
                )
                .map(PaymentTransaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal refundableAmount =
                payment.getAmountPaid()
                        .subtract(payment.getAmountRefunded())
                        .subtract(reservedAmount);

        if (requestedAmount.compareTo(refundableAmount) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Requested refund exceeds refundable amount"
            );
        }

        // 10. Generate unique refund transaction ID
        String refundTranId =
                "RF" + UUID.randomUUID()
                        .toString()
                        .replace("-", "")
                        .substring(0, 28);

        // 11. Create refund transaction
        PaymentTransaction refund = new PaymentTransaction();

        refund.setPayment(payment);
        refund.setTransactionType(PaymentTransactionType.REFUND);
        refund.setGateway(payment.getGateway());
        refund.setTranId(refundTranId);
        refund.setIdempotencyKey(idempotencyKey);
        refund.setAmount(requestedAmount);
        refund.setCurrency(payment.getCurrency());
        refund.setStatus(PaymentTransactionStatus.INITIATED);
        refund.setRefundReason(reason);

        // Flush ensures database constraints are checked here.
        transactionRepository.saveAndFlush(refund);

        // 12. Return prepared refund
        return new PreparedRefund(
                refund.getId(),
                order.getOrderNumber(),
                refund.getTranId(),
                refund.getRefundRefId(),
                refund.getAmount(),
                refund.getCurrency(),
                refund.getStatus(),
                refund.getCreatedAt(),
                originalPayment.getGatewayReference(),
                reason,
                false
        );
    }

    private void validateInput(
            BigDecimal amount,
            String reason,
            String idempotencyKey) {

        if (amount == null
                || amount.compareTo(BigDecimal.ZERO) <= 0
                || amount.scale() > 2) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid refund amount"
            );
        }

        if (reason == null
                || reason.isBlank()
                || reason.length() > 250) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid refund reason"
            );
        }

        if (idempotencyKey == null
                || !idempotencyKey.matches("^[A-Za-z0-9._:-]{16,100}$")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid Idempotency-Key"
            );
        }
    }

    public record PreparedRefund(
            Long transactionId,
            String orderNumber,
            String refundTranId,
            String refundRefId,
            BigDecimal amount,
            String currency,
            PaymentTransactionStatus status,
            java.time.LocalDateTime createdAt,
            String bankTranId,
            String reason,
            boolean alreadyExists) {
    }
}
