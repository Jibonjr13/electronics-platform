package com.electronics.backend.service;

import com.electronics.backend.entity.Order;
import com.electronics.backend.entity.Payment;
import com.electronics.backend.entity.PaymentTransaction;
import com.electronics.backend.entity.OrderStatusHistory;

import com.electronics.backend.enums.OrderActorType;
import com.electronics.backend.enums.OrderStatus;
import com.electronics.backend.enums.PaymentStatus;
import com.electronics.backend.enums.PaymentTransactionStatus;
import com.electronics.backend.enums.PaymentTransactionType;

import com.electronics.backend.repository.OrderRepository;
import com.electronics.backend.repository.PaymentRepository;
import com.electronics.backend.repository.PaymentTransactionRepository;
import com.electronics.backend.repository.OrderStatusHistoryRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class PaymentVerificationTransactionService {

    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final OrderExpiryService orderExpiryService;
    private final NotificationService notificationService;
    private final CouponRedemptionLifecycleService couponLifecycleService;

    @Transactional
    public void applyVerifiedPayment(
            String tranId,
            String valId,
            String bankTransactionId,
            BigDecimal verifiedAmount,
            String currency,
            Integer riskLevel,
            String riskTitle,
            Integer emiInstalment,
            BigDecimal emiAmount,
            String emiDescription,
            String emiIssuer,
            String cardIssuer,
            boolean emiMetadataValid
    ) {

        // =========================================
        // 1. Validate gateway verification data
        // =========================================

        if (tranId == null || tranId.isBlank()
                || valId == null || valId.isBlank()
                || verifiedAmount == null
                || currency == null || currency.isBlank()
                || riskLevel == null
                || (riskLevel != 0 && riskLevel != 1)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid payment verification data"
            );
        }

        // =========================================
        // 2. Find transaction without acquiring lock
        // =========================================

        PaymentTransaction initialTransaction =
                transactionRepository.findByTranId(tranId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Payment transaction not found"
                        ));

        Long orderId = initialTransaction
                .getPayment()
                .getOrder()
                .getId();

        // =========================================
        // 3. Lock order first
        // =========================================

        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found"
                ));

        // =========================================
        // 4. Lock payment second
        // =========================================

        Payment payment = paymentRepository.findByOrderIdForUpdate(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Payment not found"
                ));

        // =========================================
        // 5. Lock transaction last
        // =========================================

        PaymentTransaction transaction =
                transactionRepository.findByTranIdForUpdate(tranId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Payment transaction not found"
                        ));

        // =========================================
        // 6. Verify transaction relationship
        // =========================================

        if (!transaction.getPayment().getId().equals(payment.getId())
                || !transaction.getPayment().getOrder().getId().equals(order.getId())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Payment transaction relationship mismatch"
            );
        }

        // =========================================
        // 7. Verify gateway
        // =========================================

        if (!"SSLCOMMERZ".equalsIgnoreCase(transaction.getGateway())
                || !"SSLCOMMERZ".equalsIgnoreCase(payment.getGateway())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported payment gateway"
            );
        }

        // =========================================
        // 8. Verify transaction type
        // =========================================

        if (transaction.getTransactionType()
                != PaymentTransactionType.PAYMENT) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid payment transaction type"
            );
        }

        // =========================================
        // 9. Verify amount and currency
        // =========================================

        if (transaction.getAmount().compareTo(verifiedAmount) != 0
                || payment.getAmount().compareTo(verifiedAmount) != 0
                || !transaction.getCurrency().equalsIgnoreCase(currency)
                || !payment.getCurrency().equalsIgnoreCase(currency)
                || !"BDT".equalsIgnoreCase(currency)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Payment amount or currency mismatch"
            );
        }

        // =========================================
        // 10. Idempotent callback handling
        // =========================================

        if (transaction.getStatus() == PaymentTransactionStatus.SUCCESS) {

            if (!valId.equals(transaction.getValId())) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Payment validation ID mismatch"
                );
            }

            return;
        }

        // =========================================
        // 11. Never overwrite terminal transactions
        // =========================================

        if (transaction.getStatus() == PaymentTransactionStatus.FAILED
                || transaction.getStatus() == PaymentTransactionStatus.CANCELLED) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Payment transaction is already closed"
            );
        }

        // =========================================
        // 12. Save verified gateway references
        // =========================================

        transaction.setValId(valId);

        if (bankTransactionId != null && !bankTransactionId.isBlank()) {
            transaction.setGatewayReference(bankTransactionId);
        }

        // =========================================
        // 13. Save verified EMI metadata
        // =========================================

        transaction.setEmiInstalment(emiInstalment);
        transaction.setEmiAmount(emiAmount);
        transaction.setEmiDescription(limitText(emiDescription, 255));
        transaction.setEmiIssuer(limitText(emiIssuer, 150));
        transaction.setCardIssuer(limitText(cardIssuer, 150));

        // =========================================
        // 14. Detect EMI mismatch
        // =========================================

        String emiReviewReason = detectEmiMismatch(
                transaction,
                emiMetadataValid
        );

        // =========================================
        // 15. Mark gateway transaction successful
        // =========================================

        transaction.setStatus(PaymentTransactionStatus.SUCCESS);
        transaction.setFailureReason(null);

        // =========================================
        // 16. Detect duplicate successful payment
        // =========================================

        boolean paymentAlreadyReceived =
                payment.getAmountPaid() != null
                        && payment.getAmountPaid().signum() > 0;

        boolean paymentAlreadySettled =
                payment.getStatus() == PaymentStatus.PAID
                        || payment.getStatus() == PaymentStatus.PARTIALLY_REFUNDED
                        || payment.getStatus() == PaymentStatus.REFUNDED;

        if (paymentAlreadyReceived || paymentAlreadySettled) {

            flagForManualReview(
                    payment,
                    combineReasons(
                            "Multiple successful payment attempts",
                            emiReviewReason
                    )
            );

            return;
        }

        // =========================================
        // 17. Determine order expiration
        // =========================================

        boolean orderExpired =
                order.getExpiresAt() != null
                        && !order.getExpiresAt().isAfter(LocalDateTime.now());

        // =========================================
        // 18. Expire pending order if necessary
        // =========================================

        if (order.getStatus() == OrderStatus.PENDING && orderExpired) {

            orderExpiryService.expireOrder(order.getId());
        }

        // =========================================
        // 19. Handle expired order that remains pending
        // =========================================

        if (order.getStatus() == OrderStatus.PENDING && orderExpired) {

            payment.setStatus(PaymentStatus.PAID);
            payment.setAmountPaid(payment.getAmount());
            payment.setPaidAt(LocalDateTime.now());

            flagForManualReview(
                    payment,
                    combineReasons(
                            "Expired order could not be safely expired",
                            emiReviewReason
                    )
            );

            notificationService.paymentReceived(
                    order,
                    payment,
                    true
            );

            return;
        }

        // =========================================
        // 20. Handle late payment
        // =========================================

        if (order.getStatus() != OrderStatus.PENDING) {

            payment.setStatus(PaymentStatus.PAID);
            payment.setAmountPaid(payment.getAmount());
            payment.setPaidAt(LocalDateTime.now());

            flagForManualReview(
                    payment,
                    combineReasons(
                            "Successful payment for a non-pending order",
                            emiReviewReason
                    )
            );

            notificationService.paymentReceived(
                    order,
                    payment,
                    true
            );

            return;
        }

        // =========================================
        // 21. Existing risk review or new risk detected
        // =========================================

        if (payment.isRiskReviewRequired()
                || riskLevel == 1
                || emiReviewReason != null) {

            String gatewayRiskReason =
                    riskLevel == 1
                            ? (
                                riskTitle == null || riskTitle.isBlank()
                                        ? "Payment requires manual review"
                                        : riskTitle
                            )
                            : null;

            String existingRiskReason =
                    payment.isRiskReviewRequired()
                            ? payment.getRiskTitle()
                            : null;

            String reviewReason = combineReasons(
                    combineReasons(
                            existingRiskReason,
                            gatewayRiskReason
                    ),
                    emiReviewReason
            );

            payment.setStatus(PaymentStatus.PAID);
            payment.setAmountPaid(payment.getAmount());
            payment.setPaidAt(LocalDateTime.now());

            flagForManualReview(
                    payment,
                    reviewReason == null || reviewReason.isBlank()
                            ? "Payment requires manual review"
                            : reviewReason
            );

            notificationService.paymentReceived(
                    order,
                    payment,
                    true
            );

            return;
        }

        // =========================================
        // 22. Mark normal payment as PAID
        // =========================================

        payment.setStatus(PaymentStatus.PAID);
        payment.setAmountPaid(payment.getAmount());
        payment.setPaidAt(LocalDateTime.now());

        payment.setRiskReviewRequired(false);
        payment.setRiskLevel(0);
        payment.setRiskTitle(null);

        // =========================================
        // 23. Confirm order
        // =========================================

        OrderStatus previousStatus = order.getStatus();

        order.setStatus(OrderStatus.CONFIRMED);
        couponLifecycleService.redeem(order);

        OrderStatusHistory history = new OrderStatusHistory();

        history.setOrder(order);
        history.setPreviousStatus(previousStatus);
        history.setNewStatus(OrderStatus.CONFIRMED);
        history.setChangedBy(null);
        history.setActorType(OrderActorType.SYSTEM);
        history.setReason(
                "Payment successfully verified by SSLCommerz"
        );

        historyRepository.save(history);

        // =========================================
        // 24. Notify payment received
        // =========================================

        notificationService.paymentReceived(
                order,
                payment,
                false
        );
    }

    // =========================================
    // Detect EMI verification mismatch
    // =========================================

    private String detectEmiMismatch(
            PaymentTransaction transaction,
            boolean emiMetadataValid
    ) {

        if (!emiMetadataValid) {
            return "Invalid EMI information returned by gateway";
        }

        if (transaction.isEmiEnabled()) {

            Integer selectedInstallment =
                    transaction.getEmiSelectedInstallment();

            Integer verifiedInstallment =
                    transaction.getEmiInstalment();

            if (selectedInstallment == null
                    || verifiedInstallment == null
                    || !selectedInstallment.equals(verifiedInstallment)) {

                return "Gateway EMI installment mismatch";
            }

            if (transaction.getEmiAmount() == null
                    || transaction.getEmiAmount().signum() < 0) {

                return "Invalid gateway EMI amount";
            }

            if (transaction.getEmiIssuer() == null || transaction.getEmiIssuer().isBlank()) {
                return "Gateway EMI issuer information missing";
            }
            if (transaction.getEmiOfferId() != null) {
                String actual = EmiOfferService.normalize(transaction.getEmiIssuer());
                boolean issuerMatches = transaction.getEmiIssuerAliasesSnapshot() != null
                        && java.util.Arrays.stream(transaction.getEmiIssuerAliasesSnapshot().split("\\|"))
                        .map(EmiOfferService::normalize).anyMatch(actual::equals);
                if (!issuerMatches) return "Gateway EMI issuer does not match selected bank offer";
            }
            return null;
        }

        boolean unexpectedInstallment =
                transaction.getEmiInstalment() != null
                        && transaction.getEmiInstalment() > 0;

        boolean unexpectedEmiAmount =
                transaction.getEmiAmount() != null
                        && transaction.getEmiAmount().signum() > 0;

        boolean unexpectedEmiIssuer =
                transaction.getEmiIssuer() != null
                        && !transaction.getEmiIssuer().isBlank();

        if (unexpectedInstallment
                || unexpectedEmiAmount
                || unexpectedEmiIssuer) {

            return "Unexpected EMI information for regular payment";
        }

        return null;
    }

    // =========================================
    // Manual review flag
    // =========================================

    private void flagForManualReview(
            Payment payment,
            String title
    ) {

        payment.setRiskReviewRequired(true);
        payment.setRiskLevel(1);

        payment.setRiskTitle(
                limitText(title, 50)
        );
    }

    // =========================================
    // Combine review reasons
    // =========================================

    private String combineReasons(
            String first,
            String second
    ) {

        if (first == null || first.isBlank()) {
            return second;
        }

        if (second == null || second.isBlank()) {
            return first;
        }

        return first + "; " + second;
    }

    // =========================================
    // Limit database text length
    // =========================================

    private String limitText(
            String value,
            int maxLength
    ) {

        if (value == null || value.isBlank()) {
            return null;
        }

        String trimmed = value.trim();

        return trimmed.substring(
                0,
                Math.min(trimmed.length(), maxLength)
        );
    }
}