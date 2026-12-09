package com.electronics.backend.service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentVerificationServiceTest {

    @Mock
    private SslCommerzValidationClient validationClient;

    @Mock
    private PaymentVerificationTransactionService transactionService;

    @InjectMocks
    private PaymentVerificationService verificationService;

    private final JsonMapper jsonMapper = JsonMapper.builder().build();

    private JsonNode validResponse;

    @BeforeEach
    void setUp() throws Exception {

        validResponse = jsonMapper.readTree("""
                {
                    "status": "VALID",
                    "tran_id": "TXN-001",
                    "val_id": "VAL-001",
                    "amount": "1000.00",
                    "store_amount": "960.00",
                    "currency": "BDT",
                    "currency_type": "BDT",
                    "currency_amount": "1000.00",
                    "bank_tran_id": "BANK-001",
                    "risk_level": "0",
                    "risk_title": "Safe",
                    "emi_instalment": "0",
                    "emi_amount": "0.00",
                    "emi_description": "",
                    "emi_issuer": "",
                    "card_issuer": "TEST BANK"
                }
                """);
    }

    @Test
    void shouldApplyVerifiedBdtPayment() {

        when(validationClient.validate("VAL-001"))
                .thenReturn(validResponse);

        verificationService.verify("TXN-001", "VAL-001");

        verify(transactionService).applyVerifiedPayment(
                eq("TXN-001"),
                eq("VAL-001"),
                eq("BANK-001"),
                eq(new BigDecimal("1000.00")),
                eq("BDT"),
                eq(0),
                eq("Safe"),
                isNull(),
                eq(new BigDecimal("0.00")),
                eq(""),
                eq(""),
                eq("TEST BANK"),
                eq(true)
        );
    }

    @Test
    void shouldRejectInvalidGatewayStatus() throws Exception {

        JsonNode response = responseWith(
                "status",
                "FAILED"
        );

        when(validationClient.validate("VAL-001"))
                .thenReturn(response);

        assertThrows(
                ResponseStatusException.class,
                () -> verificationService.verify("TXN-001", "VAL-001")
        );

        verifyNoInteractions(transactionService);
    }

    @Test
    void shouldRejectCurrencyOtherThanBdt() throws Exception {

        JsonNode response = responseWith(
                "currency_type",
                "USD"
        );

        when(validationClient.validate("VAL-001"))
                .thenReturn(response);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> verificationService.verify("TXN-001", "VAL-001")
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verifyNoInteractions(transactionService);
    }

    @Test
    void shouldRejectCurrencyAmountMismatch() throws Exception {

        JsonNode response = responseWith(
                "currency_amount",
                "900.00"
        );

        when(validationClient.validate("VAL-001"))
                .thenReturn(response);

        assertThrows(
                ResponseStatusException.class,
                () -> verificationService.verify("TXN-001", "VAL-001")
        );

        verifyNoInteractions(transactionService);
    }

    @Test
    void shouldRejectInvalidCurrencyAmount() throws Exception {

        JsonNode response = responseWith(
                "currency_amount",
                "INVALID"
        );

        when(validationClient.validate("VAL-001"))
                .thenReturn(response);

        assertThrows(
                ResponseStatusException.class,
                () -> verificationService.verify("TXN-001", "VAL-001")
        );

        verifyNoInteractions(transactionService);
    }

    @Test
    void shouldRejectMissingCurrencyType() throws Exception {

        JsonNode response = responseWith(
                "currency_type",
                ""
        );

        when(validationClient.validate("VAL-001"))
                .thenReturn(response);

        assertThrows(
                ResponseStatusException.class,
                () -> verificationService.verify("TXN-001", "VAL-001")
        );

        verifyNoInteractions(transactionService);
    }

    @Test
    void shouldRejectTransactionIdMismatch() throws Exception {

        JsonNode response = responseWith(
                "tran_id",
                "ANOTHER-TXN"
        );

        when(validationClient.validate("VAL-001"))
                .thenReturn(response);

        assertThrows(
                ResponseStatusException.class,
                () -> verificationService.verify("TXN-001", "VAL-001")
        );

        verifyNoInteractions(transactionService);
    }

    private JsonNode responseWith(
            String field,
            String value
    ) throws Exception {

        String json = jsonMapper.writeValueAsString(validResponse);

        JsonNode original = jsonMapper.readTree(json);

        var mutable = (tools.jackson.databind.node.ObjectNode) original;

        mutable.put(field, value);

        return mutable;
    }
}