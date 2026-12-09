package com.electronics.backend.service;

import com.electronics.backend.config.SslCommerzProperties;

import tools.jackson.databind.JsonNode;

import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

@Component
public class SslCommerzClient {

    private final SslCommerzProperties properties;
    private final RestClient restClient;

    public SslCommerzClient(
            SslCommerzProperties properties,
            RestClient.Builder restClientBuilder
    ) {
        this.properties = properties;
        this.restClient = restClientBuilder.build();
    }

    public JsonNode createSession(
            String tranId,
            BigDecimal amount,
            String customerName,
            String customerEmail,
            String customerPhone,
            String customerAddress,
            String customerCity,
            String customerCountry,
            String orderNumber,
            boolean emiEnabled,
            Integer emiSelectedInstallment,
            Integer emiMaxInstOption,
            boolean emiAllowOnly
    ) {

        MultiValueMap<String, String> form =
                new LinkedMultiValueMap<>();

        // Merchant credentials

        form.add("store_id", properties.storeId());
        form.add("store_passwd", properties.storePassword());

        // Transaction information

        form.add("total_amount", amount.toPlainString());
        form.add("currency", "BDT");
        form.add("tran_id", tranId);

        // Callback URLs

        form.add(
                "success_url",
                properties.backendPublicUrl()
                        + "/api/payments/sslcommerz/success"
        );

        form.add(
                "fail_url",
                properties.backendPublicUrl()
                        + "/api/payments/sslcommerz/fail"
        );

        form.add(
                "cancel_url",
                properties.backendPublicUrl()
                        + "/api/payments/sslcommerz/cancel"
        );

        form.add(
                "ipn_url",
                properties.backendPublicUrl()
                        + "/api/payments/sslcommerz/ipn"
        );

        // Customer information

        form.add("cus_name", customerName);
        form.add("cus_email", customerEmail);
        form.add("cus_phone", customerPhone);
        form.add("cus_add1", customerAddress);
        form.add("cus_city", customerCity);
        form.add("cus_country", customerCountry);

        // Product information

        form.add("shipping_method", "NO");
        form.add(
                "product_name",
                "Electronics Order " + orderNumber
        );
        form.add("product_category", "Electronics");
        form.add("product_profile", "general");

        // EMI configuration

        if (emiEnabled) {

            if (emiSelectedInstallment == null
                    || emiSelectedInstallment <= 0
                    || emiMaxInstOption == null
                    || emiMaxInstOption < emiSelectedInstallment) {

                throw new IllegalArgumentException(
                        "Invalid EMI configuration"
                );
            }

            form.add("emi_option", "1");

            form.add(
                    "emi_selected_inst",
                    String.valueOf(emiSelectedInstallment)
            );

            form.add(
                    "emi_max_inst_option",
                    String.valueOf(emiMaxInstOption)
            );

            form.add(
                    "emi_allow_only",
                    emiAllowOnly ? "1" : "0"
            );
        }

        String url = properties.apiBaseUrl()
                + "/gwprocess/v4/api.php";

        return restClient.post()
                .uri(url)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .body(JsonNode.class);
    }
}