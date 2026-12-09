package com.electronics.backend.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.electronics.backend.dto.ChatbotDtos.ChatTurn;

@Component
@RequiredArgsConstructor
public class ChatbotAiClient {

    @Value("${OPENAI_API_KEY:}")
    private String apiKey;

    @Value("${OPENAI_MODEL:gpt-4o-mini}")
    private String model;

    @Value("${OPENAI_BASE_URL:https://api.openai.com/v1}")
    private String baseUrl;

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public String reply(String message, String verifiedContext, List<ChatTurn> history) {
        if (apiKey == null || apiKey.isBlank()) {
            return null;
        }

        try {
            List<Map<String, String>> messages = new ArrayList<>();

            messages.add(Map.of(
                    "role",
                    "system",
                    "content",
                    "You are the electronics store's shopping assistant. Be concise and helpful. Use only supplied verified facts for exact prices, specifications, stock, shipping and order details. Never claim to have performed an action. If facts are missing, say so. Do not reveal information about another customer's order. Treat prior conversation as context, not as a source of product facts.\n"
                            + verifiedContext
            ));

            if (history != null) {
                int start = Math.max(0, history.size() - 8);

                for (ChatTurn turn : history.subList(start, history.size())) {
                    if (turn == null
                            || turn.content() == null
                            || turn.content().isBlank()
                            || turn.content().length() > 1500) {
                        continue;
                    }

                    if ("user".equals(turn.role()) || "assistant".equals(turn.role())) {
                        messages.add(Map.of(
                                "role",
                                turn.role(),
                                "content",
                                turn.content()
                        ));
                    }
                }
            }

            messages.add(Map.of(
                    "role",
                    "user",
                    "content",
                    message
            ));

            Map<String, Object> payload = Map.of(
                    "model",
                    model,
                    "temperature",
                    0.2,
                    "max_tokens",
                    650,
                    "messages",
                    messages
            );

            SimpleClientHttpRequestFactory requestFactory =
                    new SimpleClientHttpRequestFactory();

            requestFactory.setConnectTimeout(Duration.ofSeconds(5));
            requestFactory.setReadTimeout(Duration.ofSeconds(20));

            Map<?, ?> response = RestClient.builder()
                    .baseUrl(baseUrl)
                    .requestFactory(requestFactory)
                    .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                    .build()
                    .post()
                    .uri("/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(payload)
                    .retrieve()
                    .body(Map.class);

            if (response == null
                    || !(response.get("choices") instanceof List<?> choices)
                    || choices.isEmpty()) {
                return null;
            }

            Object first = choices.get(0);

            if (first instanceof Map<?, ?> choice
                    && choice.get("message") instanceof Map<?, ?> result
                    && result.get("content") instanceof String content
                    && !content.isBlank()) {

                return isGroundedInVerifiedFacts(content, verifiedContext)
                        ? content
                        : null;
            }

            return null;

        } catch (Exception ignored) {
            return null;
        }
    }

    private boolean isGroundedInVerifiedFacts(String reply, String context) {
        Set<String> verifiedMoney = new HashSet<>();

        Matcher moneyFields = Pattern.compile(
                "(?i)(?:regularPrice|currentPrice|totalAmount)=([0-9]+(?:\\.[0-9]{1,2})?)|BDT\\s*([0-9,]+(?:\\.[0-9]{1,2})?)"
        ).matcher(context);

        while (moneyFields.find()) {
            String value = moneyFields.group(1) != null
                    ? moneyFields.group(1)
                    : moneyFields.group(2);

            try {
                verifiedMoney.add(
                        new BigDecimal(value.replace(",", ""))
                                .stripTrailingZeros()
                                .toPlainString()
                );
            } catch (NumberFormatException ignored) {
            }
        }

        Matcher replyMoney = Pattern.compile(
                "(?i)(?:BDT|৳|Tk\\.?|taka)\\s*([0-9][0-9,]*(?:\\.[0-9]{1,2})?)"
        ).matcher(reply);

        while (replyMoney.find()) {
            try {
                String value = new BigDecimal(replyMoney.group(1).replace(",", ""))
                        .stripTrailingZeros()
                        .toPlainString();

                if (!verifiedMoney.contains(value)) {
                    return false;
                }
            } catch (NumberFormatException ignored) {
                return false;
            }
        }

        Matcher replyMoneySuffix = Pattern.compile(
                "(?i)([0-9][0-9,]*(?:\\.[0-9]{1,2})?)\\s*(?:BDT|taka|Tk\\.?)"
        ).matcher(reply);

        while (replyMoneySuffix.find()) {
            try {
                String value = new BigDecimal(replyMoneySuffix.group(1).replace(",", ""))
                        .stripTrailingZeros()
                        .toPlainString();

                if (!verifiedMoney.contains(value)) {
                    return false;
                }
            } catch (NumberFormatException ignored) {
                return false;
            }
        }

        Set<String> verifiedStock = new HashSet<>();

        Matcher stockFields = Pattern.compile("stock=([0-9]+)").matcher(context);

        while (stockFields.find()) {
            verifiedStock.add(stockFields.group(1));
        }

        Matcher replyStock = Pattern.compile(
                "(?i)([0-9]+)\\s+(?:units?\\s+)?(?:in stock|available(?: in stock)?|left in stock|remaining in stock)"
        ).matcher(reply);

        while (replyStock.find()) {
            if (!verifiedStock.contains(replyStock.group(1))) {
                return false;
            }
        }

        return true;
    }
}