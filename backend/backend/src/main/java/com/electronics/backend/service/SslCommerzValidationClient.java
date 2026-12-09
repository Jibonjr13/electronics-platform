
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
public class SslCommerzValidationClient {

    private final SslCommerzProperties properties;

    private final RestClient restClient = RestClient.builder().build();

    public JsonNode validate(String valId) {

        // Validate incoming validation ID
        if (valId == null
                || valId.isBlank()
                || valId.length() > 50) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid SSLCommerz validation ID"
            );
        }

        String baseUrl = properties.apiBaseUrl();

        validateBaseUrl(baseUrl);

        try {

            return restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .scheme("https")
                            .host(URI.create(baseUrl).getHost())
                            .path("/validator/api/validationserverAPI.php")
                            .queryParam("val_id", valId)
                            .queryParam("store_id", properties.storeId())
                            .queryParam("store_passwd", properties.storePassword())
                            .queryParam("format", "json")
                            .build()
                    )
                    .retrieve()
                    .body(JsonNode.class);

        } catch (ResponseStatusException exception) {

            throw exception;

        } catch (Exception exception) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Unable to verify payment with SSLCommerz"
            );
        }
    }

    private void validateBaseUrl(String baseUrl) {

        try {

            URI uri = URI.create(baseUrl);

            String host = uri.getHost();

            boolean validHost =
                    "sandbox.sslcommerz.com".equalsIgnoreCase(host)
                    || "securepay.sslcommerz.com".equalsIgnoreCase(host);

            if (!"https".equalsIgnoreCase(uri.getScheme())
                    || !validHost
                    || uri.getUserInfo() != null
                    || uri.getQuery() != null
                    || uri.getFragment() != null) {

                throw new IllegalArgumentException(
                        "Invalid SSLCommerz API base URL"
                );
            }

        } catch (Exception exception) {

            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Invalid SSLCommerz configuration"
            );
        }
    }
}
