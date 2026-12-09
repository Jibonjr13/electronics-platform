package com.electronics.backend.service;

import com.electronics.backend.config.SslCommerzProperties;

import tools.jackson.databind.JsonNode;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class SslCommerzClientTest {

    private static final String API_URL =
            "https://sandbox.sslcommerz.com";

    private static final String BACKEND_URL =
            "https://api.example.com";

    private static final String SESSION_URL =
            API_URL + "/gwprocess/v4/gw.php?Q=test-session";

    private RestClient.Builder restClientBuilder;

    private MockRestServiceServer mockServer;

    private SslCommerzClient client;

    @BeforeEach
    void setUp() {

        restClientBuilder = RestClient.builder();

        mockServer = MockRestServiceServer
                .bindTo(restClientBuilder)
                .build();

        SslCommerzProperties properties =
                new SslCommerzProperties(
                        API_URL,
                        "test-store",
                        "test-secret",
                        BACKEND_URL,
                        false,
                        BigDecimal.ZERO,
                        0,
                        List.of(),
                        false
                );

        client = new SslCommerzClient(
                properties,
                restClientBuilder
        );
    }

    // =========================================
    // Standard Payment Request
    // =========================================

    @Test
    void shouldSendStandardPaymentRequest() {

        mockServer.expect(
                requestTo(API_URL + "/gwprocess/v4/api.php")
        )
                .andExpect(method(HttpMethod.POST))
                .andExpect(
                        content().contentTypeCompatibleWith(
                                MediaType.APPLICATION_FORM_URLENCODED
                        )
                )
                .andExpect(
                        content().string(
                                org.hamcrest.Matchers.containsString(
                                        "store_id=test-store"
                                )
                        )
                )
                .andExpect(
                        content().string(
                                org.hamcrest.Matchers.containsString(
                                        "store_passwd=test-secret"
                                )
                        )
                )
                .andExpect(
                        content().string(
                                org.hamcrest.Matchers.containsString(
                                        "total_amount=10000.00"
                                )
                        )
                )
                .andExpect(
                        content().string(
                                org.hamcrest.Matchers.containsString(
                                        "currency=BDT"
                                )
                        )
                )
                .andExpect(
                        content().string(
                                org.hamcrest.Matchers.containsString(
                                        "tran_id=EP-TEST-100"
                                )
                        )
                )
                .andExpect(
                        content().string(
                                org.hamcrest.Matchers.containsString(
                                        "success_url="
                                )
                        )
                )
                .andRespond(
                        withSuccess(
                                """
                                {
                                    "status": "SUCCESS",
                                    "GatewayPageURL": "%s"
                                }
                                """.formatted(SESSION_URL),
                                MediaType.APPLICATION_JSON
                        )
                );

        JsonNode response = client.createSession(
                "EP-TEST-100",
                new BigDecimal("10000.00"),
                "Test Customer",
                "customer@example.com",
                "01700000000",
                "Test Address",
                "Dhaka",
                "Bangladesh",
                "ORD-100",
                false,
                null,
                null,
                false
        );

        assertNotNull(response);

        assertEquals(
                "SUCCESS",
                response.path("status").asString("")
        );

        assertEquals(
                SESSION_URL,
                response.path("GatewayPageURL").asString("")
        );

        mockServer.verify();
    }

    // =========================================
    // EMI Request
    // =========================================

    @Test
    void shouldSendEmiParametersWhenEmiIsEnabled() {

        mockServer.expect(
                requestTo(API_URL + "/gwprocess/v4/api.php")
        )
                .andExpect(method(HttpMethod.POST))
                .andExpect(
                        content().string(
                                org.hamcrest.Matchers.containsString(
                                        "emi_option=1"
                                )
                        )
                )
                .andExpect(
                        content().string(
                                org.hamcrest.Matchers.containsString(
                                        "emi_selected_inst=6"
                                )
                        )
                )
                .andExpect(
                        content().string(
                                org.hamcrest.Matchers.containsString(
                                        "emi_max_inst_option=9"
                                )
                        )
                )
                .andExpect(
                        content().string(
                                org.hamcrest.Matchers.containsString(
                                        "emi_allow_only=1"
                                )
                        )
                )
                .andRespond(
                        withSuccess(
                                """
                                {
                                    "status": "SUCCESS",
                                    "GatewayPageURL": "%s"
                                }
                                """.formatted(SESSION_URL),
                                MediaType.APPLICATION_JSON
                        )
                );

        JsonNode response = client.createSession(
                "EP-EMI-100",
                new BigDecimal("10000.00"),
                "Test Customer",
                "customer@example.com",
                "01700000000",
                "Test Address",
                "Dhaka",
                "Bangladesh",
                "ORD-100",
                true,
                6,
                9,
                true
        );

        assertNotNull(response);

        assertEquals(
                "SUCCESS",
                response.path("status").asString("")
        );

        mockServer.verify();
    }

    // =========================================
    // Non-EMI Request
    // =========================================

    @Test
    void shouldNotSendEmiParametersWhenEmiIsDisabled() {

        mockServer.expect(
                requestTo(API_URL + "/gwprocess/v4/api.php")
        )
                .andExpect(method(HttpMethod.POST))
                .andExpect(
                        content().string(
                                org.hamcrest.Matchers.not(
                                        org.hamcrest.Matchers.containsString(
                                                "emi_option"
                                        )
                                )
                        )
                )
                .andRespond(
                        withSuccess(
                                """
                                {
                                    "status": "SUCCESS",
                                    "GatewayPageURL": "%s"
                                }
                                """.formatted(SESSION_URL),
                                MediaType.APPLICATION_JSON
                        )
                );

        JsonNode response = client.createSession(
                "EP-REGULAR-100",
                new BigDecimal("10000.00"),
                "Test Customer",
                "customer@example.com",
                "01700000000",
                "Test Address",
                "Dhaka",
                "Bangladesh",
                "ORD-100",
                false,
                null,
                null,
                false
        );

        assertNotNull(response);

        mockServer.verify();
    }

    // =========================================
    // Invalid EMI Configuration
    // =========================================

    @Test
    void shouldRejectInvalidEmiConfiguration() {

        assertThrows(
                IllegalArgumentException.class,
                () -> client.createSession(
                        "EP-INVALID-100",
                        new BigDecimal("10000.00"),
                        "Test Customer",
                        "customer@example.com",
                        "01700000000",
                        "Test Address",
                        "Dhaka",
                        "Bangladesh",
                        "ORD-100",
                        true,
                        null,
                        9,
                        false
                )
        );

        mockServer.verify();
    }

    @Test
    void shouldRejectEmiInstallmentGreaterThanMaximum() {

        assertThrows(
                IllegalArgumentException.class,
                () -> client.createSession(
                        "EP-INVALID-101",
                        new BigDecimal("10000.00"),
                        "Test Customer",
                        "customer@example.com",
                        "01700000000",
                        "Test Address",
                        "Dhaka",
                        "Bangladesh",
                        "ORD-100",
                        true,
                        12,
                        9,
                        false
                )
        );

        mockServer.verify();
    }
}