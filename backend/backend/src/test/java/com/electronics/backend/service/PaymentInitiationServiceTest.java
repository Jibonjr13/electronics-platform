package com.electronics.backend.service;

import com.electronics.backend.dto.PaymentInitiationResponse;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentInitiationServiceTest {

    @Mock
    private PaymentInitiationTransactionService transactionService;

    @Mock
    private SslCommerzClient sslCommerzClient;

    @Mock
    private ObjectMapper objectMapper;

    private PaymentInitiationService paymentInitiationService;

    private static final String CUSTOMER_EMAIL =
            "customer@example.com";

    private static final Long ORDER_ID = 100L;

    private static final String IDEMPOTENCY_KEY =
            "payment-test-key-123456";

    private static final String GATEWAY_URL =
            "https://sandbox.sslcommerz.com/"
                    + "gwprocess/v4/gw.php?Q=new-session";

    private static final String SERIALIZED_RESPONSE =
            "{\"status\":\"SUCCESS\"}";

    @BeforeEach
    void setUp() {

        paymentInitiationService = new PaymentInitiationService(
                transactionService,
                sslCommerzClient,
                objectMapper
        );
    }

    // =========================================
    // Helper Methods
    // =========================================

    private PaymentInitiationTransactionService.PreparedPayment
    preparedPayment(String gatewayUrl) {

        return new PaymentInitiationTransactionService.PreparedPayment(
                "EP1234567890123456789012345678",
                "ORD-TEST-100",
                new BigDecimal("10000.00"),
                "BDT",
                "Test Customer",
                CUSTOMER_EMAIL,
                "01700000000",
                "Test Address",
                "Dhaka",
                "Bangladesh",
                gatewayUrl,
                false,
                null,
                null,
                false
        );
    }

    private PaymentInitiationTransactionService.PreparedPayment
    preparedEmiPayment() {

        return new PaymentInitiationTransactionService.PreparedPayment(
                "EP1234567890123456789012345678",
                "ORD-TEST-100",
                new BigDecimal("10000.00"),
                "BDT",
                "Test Customer",
                CUSTOMER_EMAIL,
                "01700000000",
                "Test Address",
                "Dhaka",
                "Bangladesh",
                null,
                true,
                6,
                9,
                false
        );
    }

    private JsonNode successfulGatewayResponse() {

        JsonNode response = mock(JsonNode.class);
        JsonNode statusNode = mock(JsonNode.class);
        JsonNode urlNode = mock(JsonNode.class);

        when(response.isNull()).thenReturn(false);

        when(response.path("status"))
                .thenReturn(statusNode);

        when(statusNode.asString(""))
                .thenReturn("SUCCESS");

        when(response.path("GatewayPageURL"))
                .thenReturn(urlNode);

        when(urlNode.asString(""))
                .thenReturn(GATEWAY_URL);

        return response;
    }

    // =========================================
    // Idempotency Tests
    // =========================================

    @Test
    void shouldReturnConflictWhenIdempotencyKeyIsAlreadyUsed() {

        DataIntegrityViolationException databaseException =
                new DataIntegrityViolationException(
                        "Duplicate entry for "
                                + "uk_payment_transactions_idempotency"
                );

        when(transactionService.prepare(
                CUSTOMER_EMAIL,
                ORDER_ID,
                IDEMPOTENCY_KEY,
                null,
                null
        )).thenThrow(databaseException);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paymentInitiationService.initiate(
                        CUSTOMER_EMAIL,
                        ORDER_ID,
                        IDEMPOTENCY_KEY,
                        null,
                null
                )
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        assertEquals(
                "Idempotency key has already been used",
                exception.getReason()
        );

        verifyNoInteractions(sslCommerzClient);
    }

    @Test
    void shouldPropagateUnrelatedDatabaseConstraintViolation() {

        DataIntegrityViolationException databaseException =
                new DataIntegrityViolationException(
                        "Duplicate entry for another_unique_constraint"
                );

        when(transactionService.prepare(
                CUSTOMER_EMAIL,
                ORDER_ID,
                IDEMPOTENCY_KEY,
                null,
                null
        )).thenThrow(databaseException);

        DataIntegrityViolationException exception = assertThrows(
                DataIntegrityViolationException.class,
                () -> paymentInitiationService.initiate(
                        CUSTOMER_EMAIL,
                        ORDER_ID,
                        IDEMPOTENCY_KEY,
                        null,
                null
                )
        );

        assertSame(databaseException, exception);

        verifyNoInteractions(sslCommerzClient);
    }

    // =========================================
    // Gateway URL Validation Tests
    // =========================================

    @Test
    void shouldAcceptSandboxGatewayUrl() {

        String gatewayUrl =
                "https://sandbox.sslcommerz.com/"
                        + "gwprocess/v4/gw.php?Q=test-session";

        when(transactionService.prepare(
                CUSTOMER_EMAIL,
                ORDER_ID,
                IDEMPOTENCY_KEY,
                null,
                null
        )).thenReturn(preparedPayment(gatewayUrl));

        PaymentInitiationResponse response =
                paymentInitiationService.initiate(
                        CUSTOMER_EMAIL,
                        ORDER_ID,
                        IDEMPOTENCY_KEY,
                        null,
                null
                );

        assertNotNull(response);

        assertEquals(
                gatewayUrl,
                response.gatewayPageUrl()
        );

        verifyNoInteractions(sslCommerzClient);
    }

    @Test
    void shouldAcceptProductionGatewayUrl() {

        String gatewayUrl =
                "https://securepay.sslcommerz.com/"
                        + "gwprocess/v4/gw.php?Q=test-session";

        when(transactionService.prepare(
                CUSTOMER_EMAIL,
                ORDER_ID,
                IDEMPOTENCY_KEY,
                null,
                null
        )).thenReturn(preparedPayment(gatewayUrl));

        PaymentInitiationResponse response =
                paymentInitiationService.initiate(
                        CUSTOMER_EMAIL,
                        ORDER_ID,
                        IDEMPOTENCY_KEY,
                        null,
                null
                );

        assertNotNull(response);

        assertEquals(
                gatewayUrl,
                response.gatewayPageUrl()
        );

        verifyNoInteractions(sslCommerzClient);
    }

    @Test
    void shouldRejectUntrustedGatewayUrls() {

        String[] invalidUrls = {
                "https://sslcommerz.com/gwprocess/v4/gw.php",
                "https://evil.sslcommerz.com/gwprocess/v4/gw.php",
                "https://sandbox.sslcommerz.com.evil.com/gwprocess/v4/gw.php",
                "http://sandbox.sslcommerz.com/gwprocess/v4/gw.php",
                "https://sandbox.sslcommerz.com:8443/gwprocess/v4/gw.php",
                "https://user@sandbox.sslcommerz.com/gwprocess/v4/gw.php",
                "https://sandbox.sslcommerz.com/gwprocess/v4/gw.php#fragment"
        };

        for (String invalidUrl : invalidUrls) {

            when(transactionService.prepare(
                    CUSTOMER_EMAIL,
                    ORDER_ID,
                    IDEMPOTENCY_KEY,
                    null,
                null
            )).thenReturn(preparedPayment(invalidUrl));

            ResponseStatusException exception = assertThrows(
                    ResponseStatusException.class,
                    () -> paymentInitiationService.initiate(
                            CUSTOMER_EMAIL,
                            ORDER_ID,
                            IDEMPOTENCY_KEY,
                            null,
                null
                    ),
                    "Expected URL to be rejected: " + invalidUrl
            );

            assertEquals(
                    HttpStatus.BAD_GATEWAY,
                    exception.getStatusCode()
            );
        }

        verifyNoInteractions(sslCommerzClient);
    }

    // =========================================
    // Existing Session Reuse Tests
    // =========================================

    @Test
    void shouldReuseExistingGatewaySession() {

        String gatewayUrl =
                "https://sandbox.sslcommerz.com/"
                        + "gwprocess/v4/gw.php?Q=existing-session";

        when(transactionService.prepare(
                CUSTOMER_EMAIL,
                ORDER_ID,
                IDEMPOTENCY_KEY,
                null,
                null
        )).thenReturn(preparedPayment(gatewayUrl));

        PaymentInitiationResponse response =
                paymentInitiationService.initiate(
                        CUSTOMER_EMAIL,
                        ORDER_ID,
                        IDEMPOTENCY_KEY,
                        null,
                null
                );

        assertNotNull(response);

        assertEquals(
                "PENDING",
                response.transactionStatus()
        );

        assertEquals(
                gatewayUrl,
                response.gatewayPageUrl()
        );

        verify(transactionService).prepare(
                CUSTOMER_EMAIL,
                ORDER_ID,
                IDEMPOTENCY_KEY,
                null,
                null
        );

        verifyNoInteractions(sslCommerzClient);
        verifyNoInteractions(objectMapper);
    }

    // =========================================
    // New Gateway Session Tests
    // =========================================

    @Test
    void shouldCreateAndSaveNewGatewaySession() throws Exception {

        PaymentInitiationTransactionService.PreparedPayment prepared =
                preparedPayment(null);

        JsonNode gatewayResponse = successfulGatewayResponse();

        when(transactionService.prepare(
                CUSTOMER_EMAIL,
                ORDER_ID,
                IDEMPOTENCY_KEY,
                null,
                null
        )).thenReturn(prepared);

        when(sslCommerzClient.createSession(
                anyString(),
                any(BigDecimal.class),
                anyString(),
                anyString(),
                anyString(),
                anyString(),
                anyString(),
                anyString(),
                anyString(),
                anyBoolean(),
                nullable(Integer.class),
                nullable(Integer.class),
                anyBoolean()
        )).thenReturn(gatewayResponse);

        when(objectMapper.writeValueAsString(gatewayResponse))
                .thenReturn(SERIALIZED_RESPONSE);

        PaymentInitiationResponse response =
                paymentInitiationService.initiate(
                        CUSTOMER_EMAIL,
                        ORDER_ID,
                        IDEMPOTENCY_KEY,
                        null,
                null
                );

        assertNotNull(response);

        assertEquals(
                GATEWAY_URL,
                response.gatewayPageUrl()
        );

        assertEquals(
                "PENDING",
                response.transactionStatus()
        );

        verify(transactionService).markInitiated(
                prepared.tranId(),
                SERIALIZED_RESPONSE
        );

        verify(transactionService, never())
                .markFailed(anyString(), anyString());
    }

    // =========================================
    // EMI Parameter Propagation Test
    // =========================================

    @Test
    void shouldPassEmiConfigurationToGateway() throws Exception {

        PaymentInitiationTransactionService.PreparedPayment prepared =
                preparedEmiPayment();

        JsonNode gatewayResponse = successfulGatewayResponse();

        when(transactionService.prepare(
                CUSTOMER_EMAIL,
                ORDER_ID,
                IDEMPOTENCY_KEY,
                6,
                null
        )).thenReturn(prepared);

        when(sslCommerzClient.createSession(
                anyString(),
                any(BigDecimal.class),
                anyString(),
                anyString(),
                anyString(),
                anyString(),
                anyString(),
                anyString(),
                anyString(),
                anyBoolean(),
                nullable(Integer.class),
                nullable(Integer.class),
                anyBoolean()
        )).thenReturn(gatewayResponse);

        when(objectMapper.writeValueAsString(gatewayResponse))
                .thenReturn(SERIALIZED_RESPONSE);

        PaymentInitiationResponse response =
                paymentInitiationService.initiate(
                        CUSTOMER_EMAIL,
                        ORDER_ID,
                        IDEMPOTENCY_KEY,
                        6,
                null
                );

        assertNotNull(response);

        assertEquals(
                "PENDING",
                response.transactionStatus()
        );

        verify(sslCommerzClient).createSession(
                prepared.tranId(),
                prepared.amount(),
                prepared.customerName(),
                prepared.customerEmail(),
                prepared.customerPhone(),
                prepared.customerAddress(),
                prepared.customerCity(),
                prepared.customerCountry(),
                prepared.orderNumber(),
                true,
                6,
                9,
                false
        );

        verify(transactionService).markInitiated(
                prepared.tranId(),
                SERIALIZED_RESPONSE
        );
    }

    // =========================================
    // Gateway Communication Failure Test
    // =========================================

    @Test
    void shouldNotMarkTransactionFailedOnGatewayCommunicationFailure() {

        PaymentInitiationTransactionService.PreparedPayment prepared =
                preparedPayment(null);

        when(transactionService.prepare(
                CUSTOMER_EMAIL,
                ORDER_ID,
                IDEMPOTENCY_KEY,
                null,
                null
        )).thenReturn(prepared);

        when(sslCommerzClient.createSession(
                anyString(),
                any(BigDecimal.class),
                anyString(),
                anyString(),
                anyString(),
                anyString(),
                anyString(),
                anyString(),
                anyString(),
                anyBoolean(),
                nullable(Integer.class),
                nullable(Integer.class),
                anyBoolean()
        )).thenThrow(
                new RestClientException("Connection timed out")
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paymentInitiationService.initiate(
                        CUSTOMER_EMAIL,
                        ORDER_ID,
                        IDEMPOTENCY_KEY,
                        null,
                null
                )
        );

        assertEquals(
                HttpStatus.BAD_GATEWAY,
                exception.getStatusCode()
        );

        assertTrue(
                exception.getReason().contains("reconciliation")
        );

        verify(transactionService, never())
                .markFailed(anyString(), anyString());

        verify(transactionService, never())
                .markInitiated(anyString(), anyString());
    }

    // =========================================
    // Gateway Failure Response Test
    // =========================================

    @Test
    void shouldMarkTransactionFailedWhenGatewayRejectsSession() {

        PaymentInitiationTransactionService.PreparedPayment prepared =
                preparedPayment(null);

        JsonNode gatewayResponse = mock(JsonNode.class);
        JsonNode statusNode = mock(JsonNode.class);
        JsonNode urlNode = mock(JsonNode.class);
        JsonNode reasonNode = mock(JsonNode.class);

        when(gatewayResponse.isNull()).thenReturn(false);

        when(gatewayResponse.path("status"))
                .thenReturn(statusNode);

        when(statusNode.asString(""))
                .thenReturn("FAILED");

        when(gatewayResponse.path("GatewayPageURL"))
                .thenReturn(urlNode);

        when(urlNode.asString(""))
                .thenReturn("");

        when(gatewayResponse.path("failedreason"))
                .thenReturn(reasonNode);

        when(reasonNode.asString("Gateway session creation failed"))
                .thenReturn("Merchant configuration error");

        when(transactionService.prepare(
                CUSTOMER_EMAIL,
                ORDER_ID,
                IDEMPOTENCY_KEY,
                null,
                null
        )).thenReturn(prepared);

        when(sslCommerzClient.createSession(
                anyString(),
                any(BigDecimal.class),
                anyString(),
                anyString(),
                anyString(),
                anyString(),
                anyString(),
                anyString(),
                anyString(),
                anyBoolean(),
                nullable(Integer.class),
                nullable(Integer.class),
                anyBoolean()
        )).thenReturn(gatewayResponse);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paymentInitiationService.initiate(
                        CUSTOMER_EMAIL,
                        ORDER_ID,
                        IDEMPOTENCY_KEY,
                        null,
                null
                )
        );

        assertEquals(
                HttpStatus.BAD_GATEWAY,
                exception.getStatusCode()
        );

        verify(transactionService).markFailed(
                prepared.tranId(),
                "Merchant configuration error"
        );

        verify(transactionService, never())
                .markInitiated(anyString(), anyString());
    }

    // =========================================
    // Gateway Session Persistence Failure Test
    // =========================================

    @Test
    void shouldRequireReconciliationWhenGatewaySessionCannotBeSaved()
            throws Exception {

        PaymentInitiationTransactionService.PreparedPayment prepared =
                preparedPayment(null);

        JsonNode gatewayResponse = successfulGatewayResponse();

        when(transactionService.prepare(
                CUSTOMER_EMAIL,
                ORDER_ID,
                IDEMPOTENCY_KEY,
                null,
                null
        )).thenReturn(prepared);

        when(sslCommerzClient.createSession(
                anyString(),
                any(BigDecimal.class),
                anyString(),
                anyString(),
                anyString(),
                anyString(),
                anyString(),
                anyString(),
                anyString(),
                anyBoolean(),
                nullable(Integer.class),
                nullable(Integer.class),
                anyBoolean()
        )).thenReturn(gatewayResponse);

        when(objectMapper.writeValueAsString(gatewayResponse))
                .thenThrow(
                        new RuntimeException("Serialization failed")
                );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> paymentInitiationService.initiate(
                        CUSTOMER_EMAIL,
                        ORDER_ID,
                        IDEMPOTENCY_KEY,
                        null,
                null
                )
        );

        assertEquals(
                HttpStatus.BAD_GATEWAY,
                exception.getStatusCode()
        );

        assertTrue(
                exception.getReason().contains("Reconciliation")
        );

        verify(transactionService, never())
                .markFailed(anyString(), anyString());

        verify(transactionService, never())
                .markInitiated(anyString(), anyString());
    }
}