package com.electronics.backend.service;

import com.electronics.backend.dto.PaymentInitiationResponse;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import lombok.RequiredArgsConstructor;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class PaymentInitiationService {

    private final PaymentInitiationTransactionService transactionService;
    private final SslCommerzClient sslCommerzClient;
    private final ObjectMapper objectMapper;

    // =========================================
    // Initiate Online Payment
    // =========================================

    public PaymentInitiationResponse initiate(
            String customerEmail, Long orderId, String idempotencyKey,
            Integer emiSelectedInstallment
    ) {
        return initiate(customerEmail, orderId, idempotencyKey, emiSelectedInstallment, null);
    }

    public PaymentInitiationResponse initiate(
            String customerEmail,
            Long orderId,
            String idempotencyKey,
            Integer emiSelectedInstallment,
            Long emiOfferId
    ) {

        // Step 1: Prepare transaction in database.

        PaymentInitiationTransactionService.PreparedPayment prepared;

        try {

            prepared = transactionService.prepare(
                    customerEmail,
                    orderId,
                    idempotencyKey,
                    emiSelectedInstallment,
                    emiOfferId
            );

        } catch (DataIntegrityViolationException exception) {

            /*
             * A duplicate idempotency key may be used concurrently
             * for another order.
             *
             * The transactionService.prepare() transaction must
             * roll back before this exception is handled here.
             */

            if (isIdempotencyConstraintViolation(exception)) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Idempotency key has already been used",
                        exception
                );
            }

            throw exception;
        }

        // Step 2: Reuse existing gateway session.

        if (prepared.existingGatewayUrl() != null) {

            validateGatewayUrl(prepared.existingGatewayUrl());

            return new PaymentInitiationResponse(
                    orderId,
                    prepared.orderNumber(),
                    prepared.tranId(),
                    prepared.existingGatewayUrl(),
                    prepared.amount(),
                    prepared.currency(),
                    "PENDING"
            );
        }

        // Step 3: Communicate with SSLCommerz.

        JsonNode response;

        try {

            response = sslCommerzClient.createSession(
                    prepared.tranId(),
                    prepared.amount(),
                    prepared.customerName(),
                    prepared.customerEmail(),
                    prepared.customerPhone(),
                    prepared.customerAddress(),
                    prepared.customerCity(),
                    prepared.customerCountry(),
                    prepared.orderNumber(),

                    // EMI parameters
                    prepared.emiEnabled(),
                    prepared.emiSelectedInstallment(),
                    prepared.emiMaxInstOption(),
                    prepared.emiAllowOnly()
            );

        } catch (RestClientException exception) {

            /*
             * A network timeout does not prove that SSLCommerz
             * failed to create the payment session.
             *
             * Keep the transaction in INITIATED status.
             * Reconciliation is required.
             */

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Payment gateway communication failed. "
                            + "Payment status requires reconciliation."
            );
        }

        // Step 4: Validate gateway response.

        if (response == null || response.isNull()) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Empty response from payment gateway"
            );
        }

        String gatewayStatus = response
                .path("status")
                .asString("");

        String gatewayUrl = response
                .path("GatewayPageURL")
                .asString("");

        if (!"SUCCESS".equalsIgnoreCase(gatewayStatus)
                || gatewayUrl.isBlank()) {

            String reason = response
                    .path("failedreason")
                    .asString("Gateway session creation failed");

            transactionService.markFailed(
                    prepared.tranId(),
                    reason
            );

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Unable to create payment session"
            );
        }

        // Step 5: Validate gateway URL.

        validateGatewayUrl(gatewayUrl);

        // Step 6: Save gateway response.

        try {

            String storedResponse = objectMapper.writeValueAsString(
                    response
            );

            transactionService.markInitiated(
                    prepared.tranId(),
                    storedResponse
            );

        } catch (Exception exception) {

            /*
             * Gateway may already have created the session.
             * Do not mark this transaction FAILED automatically.
             */

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Payment session was created but could not be "
                            + "saved. Reconciliation is required."
            );
        }

        // Step 7: Return payment session details.

        return new PaymentInitiationResponse(
                orderId,
                prepared.orderNumber(),
                prepared.tranId(),
                gatewayUrl,
                prepared.amount(),
                prepared.currency(),
                "PENDING"
        );
    }

    // =========================================
    // Check Idempotency Constraint Violation
    // =========================================

    private boolean isIdempotencyConstraintViolation(
            DataIntegrityViolationException exception
    ) {

        Throwable cause = exception;

        while (cause != null) {

            String message = cause.getMessage();

            if (message != null
                    && message.toLowerCase(Locale.ROOT)
                            .contains(
                                    "uk_payment_transactions_idempotency"
                            )) {

                return true;
            }

            cause = cause.getCause();
        }

        return false;
    }

    // =========================================
    // Validate SSLCommerz Gateway URL
    // =========================================

    private void validateGatewayUrl(String gatewayUrl) {

        try {

            URI uri = URI.create(gatewayUrl);

            String scheme = uri.getScheme();
            String host = uri.getHost();

            boolean validScheme = scheme != null
                    && scheme.equalsIgnoreCase("https");

            boolean validHost = host != null
                    && (
                        host.equalsIgnoreCase("sandbox.sslcommerz.com")
                        || host.equalsIgnoreCase("securepay.sslcommerz.com")
                    );

            boolean validPort = uri.getPort() == -1
                    || uri.getPort() == 443;

            boolean validUri = uri.isAbsolute()
                    && !uri.isOpaque()
                    && uri.getRawUserInfo() == null
                    && uri.getRawFragment() == null;

            if (!validScheme
                    || !validHost
                    || !validPort
                    || !validUri) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Invalid payment gateway URL"
                );
            }

        } catch (IllegalArgumentException exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Invalid payment gateway URL"
            );
        }
    }
}