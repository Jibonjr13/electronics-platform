
package com.electronics.backend.service;

import com.electronics.backend.config.SslCommerzProperties;

import tools.jackson.databind.JsonNode;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;

@Component
@RequiredArgsConstructor
public class SslCommerzTransactionQueryClient {

    private final SslCommerzProperties properties;

    private final RestClient restClient = RestClient.builder().build();

    public JsonNode queryByTransactionId(String tranId) {

        if (tranId == null
                || tranId.isBlank()
                || tranId.length() > 50) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid transaction ID"
            );
        }

        URI baseUri;

        try {
            baseUri = URI.create(properties.apiBaseUrl());

            String host = baseUri.getHost();

            boolean validHost =
                    "sandbox.sslcommerz.com".equalsIgnoreCase(host)
                    || "securepay.sslcommerz.com".equalsIgnoreCase(host);

            if (!"https".equalsIgnoreCase(baseUri.getScheme())
                    || !validHost
                    || baseUri.getUserInfo() != null
                    || baseUri.getQuery() != null
                    || baseUri.getFragment() != null) {

                throw new IllegalArgumentException();
            }

        } catch (Exception exception) {

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Invalid SSLCommerz configuration"
            );
        }

        try {

            JsonNode response = restClient.get()

                    .uri(uriBuilder -> uriBuilder
                            .scheme("https")
                            .host(baseUri.getHost())
                            .path("/validator/api/merchantTransIDvalidationAPI.php")
                            .queryParam("tran_id", tranId)
                            .queryParam("store_id", properties.storeId())
                            .queryParam("store_passwd", properties.storePassword())
                            .queryParam("format", "json")
                            .build()
                    )

                    .retrieve()
                    .body(JsonNode.class);

            if (response == null || response.isNull()) {

                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Empty SSLCommerz transaction query response"
                );
            }

            return response;

        } catch (ResponseStatusException exception) {

            throw exception;

        } catch (Exception exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Unable to query transaction status from SSLCommerz"
            );
        }
    }
}
