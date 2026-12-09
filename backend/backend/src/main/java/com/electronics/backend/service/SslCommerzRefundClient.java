
package com.electronics.backend.service;

import com.electronics.backend.config.SslCommerzProperties;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;

import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.net.URI;

@Component
@RequiredArgsConstructor
public class SslCommerzRefundClient {

    private static final String REFUND_API =
        "/validator/api/merchantTransIDvalidationAPI.php";

    private final SslCommerzProperties properties;

    private final RestClient restClient = RestClient.create();

    public JsonNode initiateRefund(
        String bankTranId,
        String refundTranId,
        BigDecimal amount,
        String remarks
    ) {
        validateConfiguration();

        URI uri = UriComponentsBuilder
            .fromUriString(properties.apiBaseUrl())
            .path(REFUND_API)
            .queryParam("bank_tran_id", bankTranId)
            .queryParam("refund_trans_id", refundTranId)
            .queryParam("store_id", properties.storeId())
            .queryParam("store_passwd", properties.storePassword())
            .queryParam("refund_amount", amount.toPlainString())
            .queryParam("refund_remarks", remarks)
            .queryParam("format", "json")
            .build()
            .encode()
            .toUri();

        return execute(uri, "SSLCommerz refund request failed");
    }

    public JsonNode queryRefundStatus(String refundRefId) {

        if (refundRefId == null || refundRefId.isBlank()) {
            throw new IllegalArgumentException(
                "Refund reference ID is required"
            );
        }

        validateConfiguration();

        URI uri = UriComponentsBuilder
            .fromUriString(properties.apiBaseUrl())
            .path(REFUND_API)
            .queryParam("refund_ref_id", refundRefId)
            .queryParam("store_id", properties.storeId())
            .queryParam("store_passwd", properties.storePassword())
            .queryParam("format", "json")
            .build()
            .encode()
            .toUri();

        return execute(uri, "SSLCommerz refund status query failed");
    }

    private JsonNode execute(URI uri, String errorMessage) {

        return restClient.get()
            .uri(uri)
            .retrieve()
            .onStatus(
                status -> status.isError(),
                (request, response) -> {
                    throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        errorMessage
                    );
                }
            )
            .body(JsonNode.class);
    }

    private void validateConfiguration() {

        URI uri = URI.create(properties.apiBaseUrl());

        String host = uri.getHost();

        boolean validHost =
            "sandbox.sslcommerz.com".equalsIgnoreCase(host)
            || "securepay.sslcommerz.com".equalsIgnoreCase(host);

        if (
            !validHost
            || !"https".equalsIgnoreCase(uri.getScheme())
            || uri.getUserInfo() != null
            || uri.getQuery() != null
            || uri.getFragment() != null
        ) {
            throw new IllegalStateException(
                "Invalid SSLCommerz API configuration"
            );
        }

        if (
            properties.storeId() == null
            || properties.storeId().isBlank()
            || properties.storePassword() == null
            || properties.storePassword().isBlank()
        ) {
            throw new IllegalStateException(
                "SSLCommerz credentials are not configured"
            );
        }
    }
}
