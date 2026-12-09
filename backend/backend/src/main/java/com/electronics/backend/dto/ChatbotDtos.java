package com.electronics.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class ChatbotDtos {

    private ChatbotDtos() {
    }

    public record ChatTurn(
            String role,
            String content
    ) {
    }

    public record ChatRequest(
            String message,
            String orderNumber,
            Boolean requestHandoff,
            List<ChatTurn> history
    ) {
    }

    public record ProductFact(
            Long id,
            String name,
            String sku,
            String brand,
            String category,
            BigDecimal regularPrice,
            BigDecimal currentPrice,
            String priceStatus,
            Integer stockQuantity,
            String imageUrl,
            String productUrl,
            List<String> specifications
    ) {
    }

    public record OrderFact(
            String orderNumber,
            String status,
            BigDecimal totalAmount,
            String currency,
            String paymentStatus,
            String shippingMethod,
            String shipmentStatus,
            String carrierName,
            String trackingNumber,
            String trackingUrl,
            LocalDateTime estimatedDeliveryAt,
            LocalDateTime createdAt
    ) {
    }

    public record ChatResponse(
            String reply,
            List<ProductFact> products,
            OrderFact order,
            boolean handoffAvailable,
            Long supportTicketId
    ) {
    }

    public record TicketResponse(
            Long id,
            String status,
            String subject,
            String message,
            String customerName,
            String customerEmail,
            LocalDateTime createdAt
    ) {
    }
}