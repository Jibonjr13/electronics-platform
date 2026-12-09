package com.electronics.backend.service;

import com.electronics.backend.entity.*;
import com.electronics.backend.enums.*;
import com.electronics.backend.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

import static com.electronics.backend.dto.ChatbotDtos.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ShoppingChatbotService {

    private final ProductRepository products;
    private final ProductDiscountRepository discounts;
    private final FlashSaleItemRepository flashSaleItems;
    private final ProductSpecificationRepository specifications;
    private final UserRepository users;
    private final OrderRepository orders;
    private final PaymentRepository payments;
    private final ShippingMethodRepository shipping;
    private final ChatbotSupportTicketRepository tickets;
    private final ShipmentRepository shipments;
    private final ChatbotAiClient aiClient;

    @Transactional
    public ChatResponse chat(ChatRequest request, String email) {
        if (request == null
                || request.message() == null
                || request.message().isBlank()
                || request.message().length() > 2000) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Please enter a message (maximum 2000 characters)"
            );
        }

        if (request.history() != null && request.history().size() > 20) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Conversation history is too long"
            );
        }

        List<ChatTurn> safeHistory = request.history() == null
                ? List.of()
                : request.history().stream()
                        .filter(turn -> turn != null
                                && turn.content() != null
                                && turn.content().length() <= 1500)
                        .filter(turn -> "user".equals(turn.role())
                                || "assistant".equals(turn.role()))
                        .skip(Math.max(0, request.history().size() - 8L))
                        .toList();

        User customer = email == null
                ? null
                : users.findByEmailWithRoles(email).orElse(null);

        boolean isCustomer = customer != null
                && customer.getAccountStatus() == AccountStatus.ACTIVE
                && customer.getRoles().stream()
                        .anyMatch(role -> "CUSTOMER".equals(role.getName()));

        String message = request.message().trim();

        String searchContext = message + " " + safeHistory.stream()
                .filter(turn -> "user".equals(turn.role()))
                .map(ChatTurn::content)
                .reduce("", (a, b) -> a + " " + b);

        List<ProductFact> facts = findRelevantProducts(searchContext);

        OrderFact order = null;

        String requestedOrderNumber = request.orderNumber() != null
                && !request.orderNumber().isBlank()
                ? request.orderNumber().trim()
                : extractOrderNumber(message);

        boolean orderRequested = normalizedOrderIntent(message);

        if (requestedOrderNumber != null || orderRequested) {
            if (!isCustomer) {
                throw new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Please sign in to check your order"
                );
            }

            Order ownedOrder = requestedOrderNumber != null
                    ? orders.findByOrderNumber(requestedOrderNumber)
                            .filter(value -> value.getUser().getId().equals(customer.getId()))
                            .orElseThrow(() -> new ResponseStatusException(
                                    HttpStatus.NOT_FOUND,
                                    "Order not found for your account"
                            ))
                    : orders.findTopByUser_IdOrderByCreatedAtDesc(customer.getId())
                            .orElseThrow(() -> new ResponseStatusException(
                                    HttpStatus.NOT_FOUND,
                                    "No orders were found in your account"
                            ));

            Payment payment = payments.findByOrderId(ownedOrder.getId()).orElse(null);
            Shipment shipment = shipments.findByOrderId(ownedOrder.getId()).orElse(null);

            order = new OrderFact(
                    ownedOrder.getOrderNumber(),
                    ownedOrder.getStatus().name(),
                    ownedOrder.getTotalAmount(),
                    ownedOrder.getCurrency(),
                    payment == null ? null : payment.getStatus().name(),
                    ownedOrder.getShippingMethodName(),
                    shipment == null ? null : shipment.getStatus().name(),
                    shipment == null ? null : shipment.getCarrierName(),
                    shipment == null ? null : shipment.getTrackingNumber(),
                    shipment == null ? null : shipment.getTrackingUrl(),
                    shipment == null ? null : shipment.getEstimatedDeliveryAt(),
                    ownedOrder.getCreatedAt()
            );
        }

        if (Boolean.TRUE.equals(request.requestHandoff())) {
            if (!isCustomer) {
                throw new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Please sign in before requesting customer support"
                );
            }

            ChatbotSupportTicket ticket = new ChatbotSupportTicket();
            ticket.setCustomer(customer);
            ticket.setSubject(
                    message.length() > 150
                            ? message.substring(0, 150)
                            : message
            );
            ticket.setMessage(message);

            ticket = tickets.save(ticket);

            return new ChatResponse(
                    "Your support request has been submitted. Our support team will follow up through your account contact details.",
                    facts,
                    order,
                    true,
                    ticket.getId()
            );
        }

        String context = buildContext(facts, order);

        boolean catalogIntent = message.toLowerCase(Locale.ROOT).matches(
                ".*\\b(price|cost|stock|available|specification|specs|recommend|product|compare|laptop|phone|mobile|computer|tablet)\\b.*"
        );

        String reply = order != null || (catalogIntent && facts.isEmpty())
                ? null
                : aiClient.reply(message, context, safeHistory);

        if (reply == null) {
            reply = deterministicReply(message, facts, order);
        }

        return new ChatResponse(reply, facts, order, isCustomer, null);
    }

    private List<ProductFact> findRelevantProducts(String query) {
        String normalized = query.toLowerCase(Locale.ROOT);

        List<Product> catalog = products.findAll(
                PageRequest.of(0, 100, Sort.by(Sort.Direction.DESC, "createdAt"))
        ).getContent();

        List<Product> matches = catalog.stream()
                .filter(Product::isActive)
                .map(product -> {
                    String name = product.getName().toLowerCase(Locale.ROOT);
                    String brand = product.getBrand().getName().toLowerCase(Locale.ROOT);
                    String category = product.getCategory().getName().toLowerCase(Locale.ROOT);

                    String description = product.getDescription() == null
                            ? ""
                            : product.getDescription().toLowerCase(Locale.ROOT);

                    String searchable = name + " " + brand + " " + category + " " + description;

                    long tokenMatches = Arrays.stream(normalized.split("\\s+"))
                            .filter(token -> token.length() > 2 && searchable.contains(token))
                            .count();

                    long score = tokenMatches
                            + (normalized.contains(name) ? 10 : 0)
                            + (normalized.contains(brand) ? 4 : 0)
                            + (normalized.contains(category) ? 3 : 0);

                    return Map.entry(product, score);
                })
                .filter(entry -> entry.getValue() > 0
                        || (!normalized.matches(".*\\b(laptop|phone|mobile|computer|tablet)\\b.*")
                        && normalized.matches(".*\\b(product|recommend)\\b.*")))
                .sorted(Map.Entry.<Product, Long>comparingByValue().reversed())
                .limit(8)
                .map(Map.Entry::getKey)
                .toList();

        Map<Long, ProductDiscount> activeDiscounts = new HashMap<>();
        Map<Long, FlashSaleItem> activeSales = new HashMap<>();

        flashSaleItems.findActive(LocalDateTime.now()).stream()
                .filter(item -> item.getQuantityLimit()
                        - item.getReservedQuantity()
                        - item.getSoldQuantity() > 0)
                .forEach(item -> activeSales.put(item.getProduct().getId(), item));

        if (!matches.isEmpty()) {
            discounts.findActiveDiscounts(
                    matches.stream().map(Product::getId).toList(),
                    DiscountStatus.ENABLED,
                    LocalDateTime.now()
            ).forEach(discount ->
                    activeDiscounts.put(discount.getProduct().getId(), discount)
            );
        }

        return matches.stream()
                .map(product -> {
                    BigDecimal currentPrice = product.getPrice();

                    ProductDiscount discount = activeDiscounts.get(product.getId());

                    if (currentPrice != null && discount != null) {
                        BigDecimal reduction = discount.getDiscountType() == DiscountType.PERCENTAGE
                                ? currentPrice.multiply(discount.getDiscountValue())
                                        .divide(
                                                new BigDecimal("100"),
                                                2,
                                                RoundingMode.HALF_UP
                                        )
                                : discount.getDiscountValue();

                        currentPrice = currentPrice.subtract(reduction).max(BigDecimal.ZERO);
                    }

                    FlashSaleItem sale = activeSales.get(product.getId());

                    if (sale != null
                            && (currentPrice == null
                            || sale.getSalePrice().compareTo(currentPrice) < 0)) {
                        currentPrice = sale.getSalePrice();
                    }

                    List<String> specs = specifications.findAllByProduct_Id(product.getId())
                            .stream()
                            .limit(15)
                            .map(spec -> {
                                String value = spec.getOption() != null
                                        ? spec.getOption().getValue()
                                        : spec.getTextValue() != null
                                                ? spec.getTextValue()
                                                : spec.getNumberValue() != null
                                                        ? spec.getNumberValue().toPlainString()
                                                        : spec.getBooleanValue() == null
                                                                ? "Not specified"
                                                                : spec.getBooleanValue().toString();

                                return spec.getAttribute().getName()
                                        + (spec.getAttribute().getUnit() == null
                                                ? ""
                                                : " (" + spec.getAttribute().getUnit() + ")")
                                        + ": " + value;
                            })
                            .toList();

                    return new ProductFact(
                            product.getId(),
                            product.getName(),
                            product.getSku(),
                            product.getBrand().getName(),
                            product.getCategory().getName(),
                            product.getPrice(),
                            currentPrice,
                            product.getPriceStatus().name(),
                            product.getStockQuantity(),
                            product.getImageUrl(),
                            "/products/" + product.getId(),
                            specs
                    );
                })
                .toList();
    }

    private String buildContext(List<ProductFact> productFacts, OrderFact order) {
        StringBuilder context = new StringBuilder(
                "VERIFIED DATABASE FACTS. Never invent product, price, stock, shipping or order details. If a fact is absent, say you cannot verify it. Currency is BDT.\n"
        );

        for (ProductFact product : productFacts) {
            context.append("PRODUCT id=").append(product.id())
                    .append(" name=").append(product.name())
                    .append(" SKU=").append(product.sku())
                    .append(" brand=").append(product.brand())
                    .append(" category=").append(product.category())
                    .append(" priceStatus=").append(product.priceStatus())
                    .append(" regularPrice=").append(product.regularPrice())
                    .append(" currentPrice=").append(product.currentPrice())
                    .append(" stock=").append(product.stockQuantity())
                    .append(" specifications=")
                    .append(String.join("; ", product.specifications()))
                    .append("\n");
        }

        if (order != null) {
            context.append("AUTHENTICATED CUSTOMER'S OWN ORDER: ")
                    .append(order)
                    .append("\n");
        }

        List<String> methods = shipping.findAllByActiveTrueOrderByDeliveryChargeAsc()
                .stream()
                .map(method -> method.getName()
                        + ": BDT " + method.getDeliveryCharge()
                        + ", estimated " + method.getEstimatedMinDays()
                        + "-" + method.getEstimatedMaxDays() + " days")
                .toList();

        context.append("AVAILABLE SHIPPING METHODS: ")
                .append(methods)
                .append("\n");

        return context.toString();
    }

    private String extractOrderNumber(String message) {
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("\\bORD-[A-Za-z0-9]{8,40}\\b", java.util.regex.Pattern.CASE_INSENSITIVE)
                .matcher(message);

        return matcher.find()
                ? matcher.group().toUpperCase(Locale.ROOT)
                : null;
    }

    private boolean normalizedOrderIntent(String message) {
        String text = message.toLowerCase(Locale.ROOT);

        return text.contains("my order")
                || text.contains("order status")
                || text.contains("track order")
                || text.contains("where is my order")
                || text.contains("delivery status");
    }

    private String deterministicReply(
            String message,
            List<ProductFact> productFacts,
            OrderFact order
    ) {
        if (order != null) {
            return "Your order " + order.orderNumber()
                    + " is currently " + order.status()
                    + ". Payment status: "
                    + (order.paymentStatus() == null
                            ? "not available"
                            : order.paymentStatus())
                    + (order.shipmentStatus() == null
                            ? " No shipment record is available yet."
                            : " Shipment: " + order.shipmentStatus()
                                    + ". Carrier: " + order.carrierName()
                                    + ". Tracking number: " + order.trackingNumber() + ".")
                    + (order.estimatedDeliveryAt() == null
                            ? ""
                            : " Estimated delivery: " + order.estimatedDeliveryAt() + ".")
                    + ". Open My Orders for the full tracking history.";
        }

        String normalized = message.toLowerCase(Locale.ROOT);

        if (normalized.contains("shipping")
                || normalized.contains("delivery")
                || normalized.contains("deliver")) {

            List<String> options = shipping.findAllByActiveTrueOrderByDeliveryChargeAsc()
                    .stream()
                    .map(method -> method.getName()
                            + " — BDT " + method.getDeliveryCharge()
                            + " (" + method.getEstimatedMinDays()
                            + "–" + method.getEstimatedMaxDays() + " days)")
                    .toList();

            if (!options.isEmpty()) {
                return "Available delivery options from our store records:\n"
                        + String.join("\n", options);
            }
        }

        if (productFacts.isEmpty()) {
            return "I can help with product recommendations, specifications, stock and delivery information. I couldn't find verified catalog details for that request. Please share a product name or model.";
        }

        StringBuilder reply = new StringBuilder(
                "Here are matching products from our current catalog:\n"
        );

        for (ProductFact product : productFacts.stream().limit(5).toList()) {
            reply.append("• ")
                    .append(product.name())
                    .append(" — ")
                    .append("TBA".equals(product.priceStatus())
                            ? "Price not announced"
                            : product.currentPrice() == null
                                    ? "Price unavailable"
                                    : "BDT " + product.currentPrice())
                    .append("; ")
                    .append(product.stockQuantity() > 0
                            ? product.stockQuantity() + " in stock"
                            : "out of stock")
                    .append(". ")
                    .append(product.productUrl());

            if (!product.specifications().isEmpty()) {
                reply.append("\n  Specs: ")
                        .append(String.join(
                                ", ",
                                product.specifications().stream().limit(8).toList()
                        ));
            }

            reply.append("\n");
        }

        return reply.toString();
    }
}