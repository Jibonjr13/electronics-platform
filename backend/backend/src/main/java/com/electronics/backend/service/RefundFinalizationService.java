
package com.electronics.backend.service;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.electronics.backend.entity.Order;
import com.electronics.backend.entity.Payment;
import com.electronics.backend.entity.PaymentTransaction;
import com.electronics.backend.enums.PaymentStatus;
import com.electronics.backend.enums.PaymentTransactionStatus;
import com.electronics.backend.enums.PaymentTransactionType;
import com.electronics.backend.repository.OrderRepository;
import com.electronics.backend.repository.PaymentRepository;
import com.electronics.backend.repository.PaymentTransactionRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class RefundFinalizationService {

    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final CouponRedemptionLifecycleService couponLifecycleService;
    private final AppNotificationService appNotificationService;

    @Transactional
    public void applyGatewayStatus(
            String refundTranId,
            String apiConnect,
            String responseRefundRefId,
            String responseBankTranId,
            String gatewayStatus,
            String gatewayResponse) {

        // 1. Load transaction with Payment and Order.
        PaymentTransaction initial = transactionRepository
                .findByTranIdWithPaymentAndOrder(refundTranId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Refund transaction not found"
                ));

        if (initial.getTransactionType()
                != PaymentTransactionType.REFUND) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Transaction is not a refund"
            );
        }

        Long orderId = initial.getPayment().getOrder().getId();

        // 2. Consistent lock order: Order -> Payment -> Transaction.
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found"
                ));

        Payment payment = paymentRepository
                .findByOrderIdForUpdate(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Payment not found"
                ));

        PaymentTransaction transaction = transactionRepository
                .findByTranIdForUpdate(refundTranId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Refund transaction not found"
                ));

        // 3. Verify transaction ownership.
        if (transaction.getTransactionType()
                    != PaymentTransactionType.REFUND
                || transaction.getPayment() == null
                || !transaction.getPayment().getId().equals(payment.getId())
                || !payment.getOrder().getId().equals(order.getId())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Refund transaction does not match payment"
            );
        }

        // 4. Idempotency: never finalize the same refund twice.
        if (transaction.getStatus() == PaymentTransactionStatus.SUCCESS) {
            return;
        }

        if (transaction.getStatus() == PaymentTransactionStatus.FAILED
                || transaction.getStatus() == PaymentTransactionStatus.CANCELLED) {
            return;
        }

        // 5. Validate gateway connection.
        if (!"DONE".equalsIgnoreCase(apiConnect)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "SSLCommerz refund verification was unsuccessful"
            );
        }

        // 6. Verify stored refund reference.
        String storedRefundRefId = transaction.getRefundRefId();

        if (storedRefundRefId == null
                || storedRefundRefId.isBlank()
                || responseRefundRefId == null
                || !storedRefundRefId.equals(responseRefundRefId)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Refund reference verification failed"
            );
        }

        // 7. Find original successful payment transaction.
        List<PaymentTransaction> paymentTransactions =
                transactionRepository
                        .findAllByPaymentIdAndTransactionTypeOrderByCreatedAtDesc(
                                payment.getId(),
                                PaymentTransactionType.PAYMENT
                        );

        List<PaymentTransaction> successfulPayments =
                paymentTransactions.stream()
                        .filter(t -> t.getStatus()
                                == PaymentTransactionStatus.SUCCESS)
                        .toList();

        if (successfulPayments.size() != 1) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Original payment requires manual investigation"
            );
        }

        PaymentTransaction originalPayment = successfulPayments.get(0);

        // 8. Verify original bank transaction reference.
        String expectedBankTranId = originalPayment.getGatewayReference();

        if (expectedBankTranId == null
                || expectedBankTranId.isBlank()
                || responseBankTranId == null
                || !expectedBankTranId.equals(responseBankTranId)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Original bank transaction verification failed"
            );
        }

        // 9. Save verified gateway response.
        transaction.setGatewayResponse(gatewayResponse);

        // 10. Handle non-final statuses.
        if ("processing".equalsIgnoreCase(gatewayStatus)) {
            transaction.setStatus(PaymentTransactionStatus.PENDING);
            return;
        }

        if ("cancelled".equalsIgnoreCase(gatewayStatus)) {
            transaction.setStatus(PaymentTransactionStatus.CANCELLED);
            return;
        }

        // Unknown statuses must never finalize a refund.
        if (!"refunded".equalsIgnoreCase(gatewayStatus)) {
            return;
        }

        // 11. Validate internal refund amounts.
        BigDecimal amountPaid = payment.getAmountPaid();
        BigDecimal amountRefunded = payment.getAmountRefunded();
        BigDecimal refundAmount = transaction.getAmount();

        if (amountPaid == null
                || amountRefunded == null
                || refundAmount == null
                || refundAmount.compareTo(BigDecimal.ZERO) <= 0
                || amountRefunded.compareTo(BigDecimal.ZERO) < 0) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Invalid refund amount information"
            );
        }

        // 12. Ensure the original payment amount is not exceeded.
        BigDecimal updatedRefunded =
                amountRefunded.add(refundAmount);

        if (updatedRefunded.compareTo(amountPaid) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Refund exceeds the amount paid"
            );
        }

        // 13. Update payment and refund transaction atomically.
        payment.setAmountRefunded(updatedRefunded);

        if (updatedRefunded.compareTo(amountPaid) == 0) {
            payment.setStatus(PaymentStatus.REFUNDED);
            couponLifecycleService.restoreAfterFullRefund(order, "Full refund completed");
        } else {
            payment.setStatus(PaymentStatus.PARTIALLY_REFUNDED);
        }

        transaction.setStatus(PaymentTransactionStatus.SUCCESS);
        appNotificationService.create(order.getUser().getId(), null, "REFUND_COMPLETED", "Refund completed",
                "Your refund for order " + order.getOrderNumber() + " has been processed.",
                "/account/orders", "refund-completed:" + transaction.getId());
        appNotificationService.notifyRole("ADMIN", null, "REFUND_COMPLETED_ADMIN", "Refund processed",
                "A refund for order " + order.getOrderNumber() + " was completed.", "/admin/refund-investigations",
                "refund-completed-admin:" + transaction.getId());
    }
}
