
package com.electronics.backend.service;

import com.electronics.backend.config.SslCommerzProperties;
import com.electronics.backend.entity.Order;
import com.electronics.backend.entity.Payment;
import com.electronics.backend.entity.PaymentTransaction;
import com.electronics.backend.entity.EmiOffer;
import com.electronics.backend.dto.EmiOfferResponse;
import com.electronics.backend.entity.EmiOfferIssuerAlias;

import com.electronics.backend.enums.OrderStatus;
import com.electronics.backend.enums.PaymentMethod;
import com.electronics.backend.enums.PaymentStatus;
import com.electronics.backend.enums.PaymentTransactionStatus;
import com.electronics.backend.enums.PaymentTransactionType;

import com.electronics.backend.repository.OrderRepository;
import com.electronics.backend.repository.PaymentRepository;
import com.electronics.backend.repository.PaymentTransactionRepository;
import com.electronics.backend.repository.EmiOfferRepository;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaymentInitiationTransactionService {

    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final ObjectMapper objectMapper;
    private final NotificationService notificationService;
    private final SslCommerzProperties sslCommerzProperties;
    private final EmiOfferRepository emiOfferRepository;
    private final EmiOfferService emiOfferService;

    @Transactional
    public PreparedPayment prepare(String customerEmail, Long orderId,
                                   String idempotencyKey, Integer emiSelectedInstallment) {
        return prepare(customerEmail, orderId, idempotencyKey, emiSelectedInstallment, null);
    }

    @Transactional
    public PreparedPayment prepare(
            String customerEmail,
            Long orderId,
            String idempotencyKey,
            Integer emiSelectedInstallment,
            Long emiOfferId
    ) {

        // Validate idempotency key.

        if (idempotencyKey == null
                || !idempotencyKey.matches("^[A-Za-z0-9._:-]{16,100}$")) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid Idempotency-Key"
            );
        }

        if (emiOfferId != null && emiSelectedInstallment == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "EMI installment is required when an issuer offer is selected");
        }
        boolean emiEnabled = emiSelectedInstallment != null;

        // Lock order FIRST.
        // Concurrent payment initiation requests for the same order
        // must wait for this lock.

        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found"
                ));

        // Verify ownership before looking up/reusing a transaction.

        if (!order.getUser().getEmail().equals(customerEmail)) {

            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Order not found"
            );
        }

        // Check idempotency AFTER acquiring the order lock.

        var existing = transactionRepository
                .findByIdempotencyKey(idempotencyKey);

        if (existing.isPresent()) {

            return reuseExistingTransaction(
                    existing.get(),
                    order,
                    customerEmail,
                    orderId,
                    emiEnabled,
                    emiSelectedInstallment,
                    emiOfferId
            );
        }

        // Validate order status.

        if (order.getStatus() != OrderStatus.PENDING) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This order is not available for payment"
            );
        }

        // Validate order expiry.

        if (order.getExpiresAt() != null
                && !order.getExpiresAt().isAfter(LocalDateTime.now())) {

            throw new ResponseStatusException(
                    HttpStatus.GONE,
                    "Order payment session has expired"
            );
        }

        // Validate EMI merchant configuration.

        Integer emiMaxInstOption = null;
        boolean emiAllowOnly = false;
        EmiOffer selectedOffer = null;
        Long selectedOfferId = null;

        if (emiEnabled) {

            if (!sslCommerzProperties.emiEnabled()) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "EMI payment is currently unavailable"
                );
            }

            BigDecimal minimumAmount =
                    sslCommerzProperties.emiMinimumAmount();

            if (minimumAmount == null
                    || minimumAmount.compareTo(BigDecimal.ZERO) <= 0) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "EMI minimum amount is not configured"
                );
            }

            emiMaxInstOption =
                    sslCommerzProperties.emiMaxInstallmentOption();

            if (emiMaxInstOption <= 0) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "EMI installment configuration is invalid"
                );
            }

            if (emiOfferId != null) {
                EmiOfferResponse eligibleOffer = emiOfferService.eligible(orderId, customerEmail)
                        .stream().filter(o -> o.id().equals(emiOfferId)).findFirst()
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                                "Selected bank EMI offer is not eligible for this order"));
                if (!eligibleOffer.installmentOptions().contains(emiSelectedInstallment)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                            "Selected installment is not available for this bank offer");
                }
                selectedOfferId = emiOfferId;
            } else if (sslCommerzProperties.emiAllowedInstallments() == null
                    || !sslCommerzProperties.emiAllowedInstallments().contains(emiSelectedInstallment)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Selected EMI installment is not supported");
            }

            if (emiSelectedInstallment > emiMaxInstOption) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Selected EMI installment exceeds the configured maximum"
                );
            }

            emiAllowOnly = sslCommerzProperties.emiAllowOnly();
        }

        // Lock payment AFTER order.

        Payment payment = paymentRepository
                .findByOrderIdForUpdate(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Payment not found"
                ));

        // Checkout owns the EMI choice. Payment initiation may only use the
        // exact offer and tenure that were validated and persisted before order creation.
        if (!Objects.equals(payment.getEmiOfferId(), emiOfferId)
                || !Objects.equals(payment.getEmiSelectedInstallment(), emiSelectedInstallment)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Payment EMI selection must match the selection made during checkout");
        }

        // Lock issuer offer only after order and payment locks.
        if (selectedOfferId != null) {
            final Long lockedOfferId = selectedOfferId;
            selectedOffer = emiOfferRepository.findByIdForUpdate(lockedOfferId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "EMI offer not found"));
            boolean stillEligible = emiOfferService.eligible(orderId, customerEmail).stream()
                    .anyMatch(o -> o.id().equals(lockedOfferId)
                            && o.installmentOptions().contains(emiSelectedInstallment));
            if (!stillEligible) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Selected bank EMI offer is no longer eligible");
            }
        }

        if (payment.getPaymentMethod() != PaymentMethod.ONLINE) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Online payment is not enabled for this order"
            );
        }

        if (!"SSLCOMMERZ".equalsIgnoreCase(payment.getGateway())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Unsupported payment gateway"
            );
        }

        if (payment.getStatus() != PaymentStatus.PENDING
                && payment.getStatus() != PaymentStatus.FAILED) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Payment cannot be initiated in its current status"
            );
        }

        // Prevent multiple active payment attempts.

        var existingAttempts =
                transactionRepository.findAllByPaymentIdOrderByCreatedAtDesc(
                        payment.getId()
                );

        boolean activeAttemptExists = existingAttempts.stream()
                .anyMatch(existingTransaction ->
                        existingTransaction.getTransactionType()
                                == PaymentTransactionType.PAYMENT
                        && (
                                existingTransaction.getStatus()
                                        == PaymentTransactionStatus.INITIATED
                                || existingTransaction.getStatus()
                                        == PaymentTransactionStatus.PENDING
                        )
                );

        if (activeAttemptExists) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "An existing payment attempt is still active. Please wait for its verification before retrying."
            );
        }

        // Validate amount.

        BigDecimal amount = payment.getAmount();

        if (amount == null
                || amount.compareTo(new BigDecimal("10.00")) < 0
                || amount.compareTo(new BigDecimal("500000.00")) > 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Payment amount is outside the supported range"
            );
        }

        if (payment.getCurrency() == null
                || !"BDT".equalsIgnoreCase(payment.getCurrency())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unsupported payment currency"
            );
        }

        // Validate EMI eligibility.

        if (emiEnabled
                && amount.compareTo(
                        sslCommerzProperties.emiMinimumAmount()
                ) < 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Order amount does not meet the minimum EMI eligibility amount"
            );
        }

        // Create transaction.

        String tranId = generateTransactionId();

        PaymentTransaction transaction = new PaymentTransaction();

        transaction.setPayment(payment);
        transaction.setTransactionType(PaymentTransactionType.PAYMENT);
        transaction.setGateway(payment.getGateway());
        transaction.setTranId(tranId);
        transaction.setIdempotencyKey(idempotencyKey);
        transaction.setAmount(amount);
        transaction.setCurrency(payment.getCurrency());
        transaction.setStatus(PaymentTransactionStatus.INITIATED);

        // Persist EMI request metadata.

        transaction.setEmiEnabled(emiEnabled);

        transaction.setEmiSelectedInstallment(
                emiEnabled ? emiSelectedInstallment : null
        );

        transaction.setEmiMaxInstOption(
                emiEnabled ? emiMaxInstOption : null
        );

        transaction.setEmiAllowOnly(emiEnabled && emiAllowOnly);
        if (selectedOffer != null) {
            transaction.setEmiOfferId(selectedOffer.getId());
            transaction.setEmiIssuerCodeSnapshot(selectedOffer.getIssuerCode());
            transaction.setEmiIssuerNameSnapshot(selectedOffer.getIssuerName());
            transaction.setEmiOfferNameSnapshot(selectedOffer.getOfferName());
            transaction.setEmiIssuerAliasesSnapshot(selectedOffer.getIssuerAliases().stream()
                    .map(EmiOfferIssuerAlias::getNormalizedAlias)
                    .collect(java.util.stream.Collectors.joining("|")));
        }

        transactionRepository.saveAndFlush(transaction);

        payment.setStatus(PaymentStatus.PENDING);

        return new PreparedPayment(
                tranId,
                order.getOrderNumber(),
                amount,
                payment.getCurrency(),
                order.getShippingFullName(),
                order.getUser().getEmail(),
                order.getShippingPhone(),
                order.getShippingAddressLine(),
                order.getShippingCity(),
                order.getShippingCountry(),
                null,
                emiEnabled,
                emiEnabled ? emiSelectedInstallment : null,
                emiEnabled ? emiMaxInstOption : null,
                emiEnabled && emiAllowOnly
        );
    }

    private PreparedPayment reuseExistingTransaction(
            PaymentTransaction transaction,
            Order order,
            String customerEmail,
            Long orderId,
            boolean emiEnabled,
            Integer emiSelectedInstallment,
            Long emiOfferId
    ) {

        Order existingOrder = transaction.getPayment().getOrder();
        Payment existingPayment = transaction.getPayment();

        // A key must never be shared across customers or orders.

        if (!existingOrder.getUser().getEmail().equals(customerEmail)
                || !existingOrder.getId().equals(orderId)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Idempotency key has already been used"
            );
        }

        // Bind key to original payment mode and EMI tenure.

        if (transaction.isEmiEnabled() != emiEnabled
                || !Objects.equals(transaction.getEmiSelectedInstallment(), emiSelectedInstallment)
                || !Objects.equals(transaction.getEmiOfferId(), emiOfferId)) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Idempotency key cannot be reused with a different payment mode or EMI installment"
            );
        }

        // Order must still be payable.

        if (order.getStatus() != OrderStatus.PENDING
                || (order.getExpiresAt() != null
                && !order.getExpiresAt().isAfter(LocalDateTime.now()))) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This order is no longer available for payment"
            );
        }

        // Payment must still be pending.

        if (existingPayment.getStatus() != PaymentStatus.PENDING) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Payment is no longer pending"
            );
        }

        // Reuse only active payment attempts with a saved gateway response.

        if (transaction.getTransactionType() != PaymentTransactionType.PAYMENT
                || (
                        transaction.getStatus() != PaymentTransactionStatus.INITIATED
                        && transaction.getStatus() != PaymentTransactionStatus.PENDING
                )
                || transaction.getGatewayResponse() == null) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This payment attempt is no longer available for reuse. Check the payment status before retrying."
            );
        }

        try {

            JsonNode savedResponse = objectMapper.readTree(
                    transaction.getGatewayResponse()
            );

            String gatewayUrl = savedResponse
                    .path("GatewayPageURL")
                    .asString(null);

            if (gatewayUrl == null || gatewayUrl.isBlank()) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Stored payment session is unavailable"
                );
            }

            return new PreparedPayment(
                    transaction.getTranId(),
                    order.getOrderNumber(),
                    transaction.getAmount(),
                    transaction.getCurrency(),
                    order.getShippingFullName(),
                    customerEmail,
                    order.getShippingPhone(),
                    order.getShippingAddressLine(),
                    order.getShippingCity(),
                    order.getShippingCountry(),
                    gatewayUrl,
                    transaction.isEmiEnabled(),
                    transaction.getEmiSelectedInstallment(),
                    transaction.getEmiMaxInstOption(),
                    transaction.isEmiAllowOnly()
            );

        } catch (ResponseStatusException exception) {

            throw exception;

        } catch (Exception exception) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Stored payment session cannot be reused"
            );
        }
    }

    @Transactional
    public void markInitiated(
            String tranId,
            String gatewayResponse
    ) {

        PaymentTransaction transaction = transactionRepository
                .findByTranIdForUpdate(tranId)
                .orElseThrow(() -> new IllegalStateException(
                        "Payment transaction not found"
                ));

        transaction.setGatewayResponse(gatewayResponse);
        transaction.setStatus(PaymentTransactionStatus.PENDING);
    }

    @Transactional
    public void markFailed(
            String tranId,
            String failureReason
    ) {

        PaymentTransaction initialTransaction =
                transactionRepository.findByTranId(tranId)
                        .orElseThrow(() -> new IllegalStateException(
                                "Payment transaction not found"
                        ));

        Long orderId = initialTransaction
                .getPayment()
                .getOrder()
                .getId();

        // Consistent lock order: Order -> Payment -> Transaction.

        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new IllegalStateException(
                        "Order not found"
                ));

        Payment payment = paymentRepository.findByOrderIdForUpdate(orderId)
                .orElseThrow(() -> new IllegalStateException(
                        "Payment not found"
                ));

        PaymentTransaction transaction =
                transactionRepository.findByTranIdForUpdate(tranId)
                        .orElseThrow(() -> new IllegalStateException(
                                "Payment transaction not found"
                        ));

        if (!transaction.getPayment().getId().equals(payment.getId())
                || !transaction.getPayment().getOrder().getId().equals(order.getId())) {

            throw new IllegalStateException(
                    "Payment transaction relationship mismatch"
            );
        }

        if (transaction.getStatus() == PaymentTransactionStatus.SUCCESS
                || transaction.getStatus() == PaymentTransactionStatus.FAILED
                || transaction.getStatus() == PaymentTransactionStatus.CANCELLED) {

            return;
        }

        transaction.setStatus(PaymentTransactionStatus.FAILED);

        transaction.setFailureReason(
                failureReason == null || failureReason.isBlank()
                        ? "Payment session initiation failed"
                        : failureReason.substring(
                                0,
                                Math.min(failureReason.length(), 500)
                        )
        );

        if (payment.getStatus() == PaymentStatus.PAID
                || payment.getStatus() == PaymentStatus.PARTIALLY_REFUNDED
                || payment.getStatus() == PaymentStatus.REFUNDED) {

            return;
        }

        var attempts =
                transactionRepository.findAllByPaymentIdOrderByCreatedAtDesc(
                        payment.getId()
                );

        boolean hasSuccessfulAttempt = attempts.stream()
                .anyMatch(attempt ->
                        attempt.getTransactionType()
                                == PaymentTransactionType.PAYMENT
                        && attempt.getStatus()
                                == PaymentTransactionStatus.SUCCESS
                );

        boolean hasActiveAttempt = attempts.stream()
                .anyMatch(attempt ->
                        attempt.getTransactionType()
                                == PaymentTransactionType.PAYMENT
                        && (
                                attempt.getStatus()
                                        == PaymentTransactionStatus.INITIATED
                                || attempt.getStatus()
                                        == PaymentTransactionStatus.PENDING
                        )
                );

        if (hasSuccessfulAttempt || hasActiveAttempt) {
            return;
        }

        payment.setStatus(PaymentStatus.FAILED);
        notificationService.paymentFailed(order, payment);
    }

    private String generateTransactionId() {

        return "EP" + UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 28);
    }

    public record PreparedPayment(
            String tranId,
            String orderNumber,
            BigDecimal amount,
            String currency,
            String customerName,
            String customerEmail,
            String customerPhone,
            String customerAddress,
            String customerCity,
            String customerCountry,
            String existingGatewayUrl,
            boolean emiEnabled,
            Integer emiSelectedInstallment,
            Integer emiMaxInstOption,
            boolean emiAllowOnly
    ) {}
}
