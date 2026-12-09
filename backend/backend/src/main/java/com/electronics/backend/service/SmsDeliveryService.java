package com.electronics.backend.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Service
public class SmsDeliveryService {
    @Value("${app.sms.twilio.account-sid:}") private String accountSid;
    @Value("${app.sms.twilio.auth-token:}") private String authToken;
    @Value("${app.sms.twilio.from:}") private String from;

    public void send(String destination, String message) {
        if (accountSid.isBlank() || authToken.isBlank() || from.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "SMS delivery is not configured. Set TWILIO_ACCOUNT_SID, TWILIO_AUTH_TOKEN and TWILIO_FROM.");
        }
        String credentials = Base64.getEncoder().encodeToString((accountSid + ":" + authToken).getBytes(StandardCharsets.UTF_8));
        MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
        body.add("To", destination); body.add("From", from); body.add("Body", message);
        RestClient.create("https://api.twilio.com").post()
            .uri("/2010-04-01/Accounts/{sid}/Messages.json", accountSid)
            .header("Authorization", "Basic " + credentials)
            .contentType(MediaType.APPLICATION_FORM_URLENCODED)
            .body(body).retrieve().toBodilessEntity();
    }
}
