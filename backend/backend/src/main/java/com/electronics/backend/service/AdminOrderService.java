
package com.electronics.backend.service;

import com.electronics.backend.dto.AdminOrderDetailsResponse;
import com.electronics.backend.dto.AdminOrderSummaryResponse;
import com.electronics.backend.dto.AdminOrderStatusUpdateRequest;

import com.electronics.backend.entity.Order;
import com.electronics.backend.entity.OrderItem;
import com.electronics.backend.entity.OrderStatusHistory;
import com.electronics.backend.entity.Payment;
import com.electronics.backend.entity.Product;
import com.electronics.backend.entity.User;

import com.electronics.backend.enums.OrderActorType;
import com.electronics.backend.enums.OrderStatus;
import com.electronics.backend.enums.PaymentMethod;
import com.electronics.backend.enums.PaymentStatus;

import com.electronics.backend.repository.OrderItemRepository;
import com.electronics.backend.repository.OrderRepository;
import com.electronics.backend.repository.OrderStatusHistoryRepository;
import com.electronics.backend.repository.PaymentRepository;
import com.electronics.backend.repository.ProductRepository;
import com.electronics.backend.repository.UserRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;

@Service
@RequiredArgsConstructor
public class AdminOrderService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final PaymentRepository paymentRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final FlashSaleReservationService flashSaleReservationService;
    private final CouponRedemptionLifecycleService couponLifecycleService;

    @Transactional(readOnly = true)
        public Page<AdminOrderSummaryResponse> getAllOrders(
                Pageable pageable,
                String search,
                OrderStatus status,
                LocalDate fromDate,
                LocalDate toDate
        ) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "From date cannot be after to date"
                );
        }

        if (search != null && search.trim().length() > 100) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Search keyword cannot exceed 100 characters"
                );
        }

        Specification<Order> specification = (root, query, cb) -> {
                List<Predicate> predicates = new ArrayList<>();

                if (search != null && !search.isBlank()) {
                String keyword = search.trim()
                        .toLowerCase(Locale.ROOT)
                        .replace("\\", "\\\\")
                        .replace("%", "\\%")
                        .replace("_", "\\_");

                String pattern = "%" + keyword + "%";

                Join<Order, User> user = root.join("user", JoinType.INNER);

                Predicate orderNumberMatch = cb.like(
                        cb.lower(root.get("orderNumber")),
                        pattern,
                        '\\'
                );

                Predicate customerNameMatch = cb.like(
                        cb.lower(user.get("name")),
                        pattern,
                        '\\'
                );

                Predicate customerEmailMatch = cb.like(
                        cb.lower(user.get("email")),
                        pattern,
                        '\\'
                );

                predicates.add(
                        cb.or(
                                orderNumberMatch,
                                customerNameMatch,
                                customerEmailMatch
                        )
                );
                }

                if (status != null) {
                predicates.add(
                        cb.equal(root.get("status"), status)
                );
                }

                if (fromDate != null) {
                predicates.add(
                        cb.greaterThanOrEqualTo(
                                root.<LocalDateTime>get("createdAt"),
                                fromDate.atStartOfDay()
                        )
                );
                }

                if (toDate != null) {
                predicates.add(
                        cb.lessThan(
                                root.<LocalDateTime>get("createdAt"),
                                toDate.plusDays(1).atStartOfDay()
                        )
                );
                }

                return cb.and(predicates.toArray(new Predicate[0]));
        };

        return orderRepository.findAll(specification, pageable)
                .map(order -> new AdminOrderSummaryResponse(
                        order.getId(),
                        order.getOrderNumber(),
                        order.getUser().getName(),
                        order.getUser().getEmail(),
                        order.getStatus(),
                        order.getTotalAmount(),
                        order.getCurrency(),
                        order.getCreatedAt()
                ));
        }

    @Transactional(readOnly = true)
    public AdminOrderDetailsResponse getOrderDetails(Long orderId) {

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found"
                ));

        List<OrderItem> orderItems =
                orderItemRepository.findAllByOrderId(orderId);

        List<OrderStatusHistory> histories =
                historyRepository.findAllByOrderIdOrderByCreatedAtAsc(orderId);

        Payment payment = paymentRepository.findByOrderId(orderId)
                .orElse(null);

        AdminOrderDetailsResponse.PaymentDetails paymentDetails = null;

        if (payment != null) {
            paymentDetails = new AdminOrderDetailsResponse.PaymentDetails(
                    payment.getPaymentMethod(),
                    payment.getGateway(),
                    payment.getStatus(),
                    payment.getAmount(),
                    payment.getAmountPaid(),
                    payment.getAmountRefunded(),
                    payment.getCurrency(),
                    payment.getPaidAt()
            );
        }

        List<AdminOrderDetailsResponse.ItemDetails> items =
                orderItems.stream()
                        .map(item -> new AdminOrderDetailsResponse.ItemDetails(
                                item.getProduct() != null
                                        ? item.getProduct().getId()
                                        : null,
                                item.getProductName(),
                                item.getSku(),
                                item.getProductImageUrl(),
                                item.getUnitPrice(),
                                item.getQuantity(),
                                item.getLineTotal(),
                                item.getProductDiscountAmount(),
                                item.getCouponDiscountAmount(),
                                item.getNetLineTotal()
                        ))
                        .toList();

        List<AdminOrderDetailsResponse.StatusHistory> statusHistory =
                histories.stream()
                        .map(history ->
                                new AdminOrderDetailsResponse.StatusHistory(
                                        history.getPreviousStatus(),
                                        history.getNewStatus(),
                                        history.getChangedBy() != null
                                                ? history.getChangedBy().getName()
                                                : null,
                                        history.getActorType(),
                                        history.getReason(),
                                        history.getCreatedAt()
                                )
                        )
                        .toList();

        AdminOrderDetailsResponse.ShippingAddress shippingAddress =
                new AdminOrderDetailsResponse.ShippingAddress(
                        order.getShippingFullName(),
                        order.getShippingPhone(),
                        order.getShippingAddressLine(),
                        order.getShippingArea(),
                        order.getShippingCity(),
                        order.getShippingDistrict(),
                        order.getShippingDivision(),
                        order.getShippingPostalCode(),
                        order.getShippingCountry()
                );

        return new AdminOrderDetailsResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getUser().getName(),
                order.getUser().getEmail(),
                order.getStatus(),
                order.getSubtotal(),
                order.getShippingCost(),
                order.getDiscountAmount(),
                order.getProductDiscountAmount(),
                order.getCouponDiscountAmount(),
                order.getTotalAmount(),
                order.getCurrency(),
                order.getShippingMethodName(),
                shippingAddress,
                paymentDetails,
                items,
                statusHistory,
                order.getCreatedAt(),
                order.getUpdatedAt()
        );
    }

    @Transactional
    public void updateOrderStatus(
            Long orderId,
            AdminOrderStatusUpdateRequest request,
            String adminEmail
    ) {

        User admin = userRepository.findByEmail(adminEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Admin user not found"
                ));

        // Always lock the order first.
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found"
                ));

        OrderStatus previousStatus = order.getStatus();
        OrderStatus newStatus = request.status();

        if (previousStatus == newStatus) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Order already has this status"
            );
        }

        String reason = normalizeReason(request.reason());

        if (newStatus == OrderStatus.CANCELLED) {
            cancelOrder(order, admin, reason);
            return;
        }

        validateStatusTransition(previousStatus, newStatus);

        order.setStatus(newStatus);
        if (newStatus == OrderStatus.DELIVERED) flashSaleReservationService.complete(order);
        if (newStatus == OrderStatus.CONFIRMED) couponLifecycleService.redeem(order);

        saveStatusHistory(
                order,
                admin,
                previousStatus,
                newStatus,
                reason
        );

        // Queue notification in the same transaction.
        notificationService.orderStatusChanged(
                order,
                previousStatus,
                newStatus,
                reason
        );
    }

    private void cancelOrder(
            Order order,
            User admin,
            String reason
    ) {

        OrderStatus previousStatus = order.getStatus();

        if (previousStatus == OrderStatus.SHIPPED
                || previousStatus == OrderStatus.DELIVERED
                || previousStatus == OrderStatus.CANCELLED) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This order cannot be cancelled at its current status"
            );
        }

        // Lock payment after locking the order.
        Payment payment = paymentRepository
                .findByOrderIdForUpdate(order.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Payment record not found; order cannot be cancelled"
                ));

        if (payment.isRiskReviewRequired()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Order is under payment risk review and cannot be cancelled"
            );
        }

        boolean safeToCancel =
                (payment.getPaymentMethod() == PaymentMethod.COD
                        && payment.getStatus() == PaymentStatus.UNPAID)
                ||
                (payment.getPaymentMethod() == PaymentMethod.ONLINE
                        && (payment.getStatus() == PaymentStatus.FAILED
                        || payment.getStatus() == PaymentStatus.CANCELLED));

        if (!safeToCancel) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This payment must be resolved before the order can be cancelled"
            );
        }

        // Restore stock only if this order actually reserved stock.
        if (order.isStockDeducted()) {
            restoreReservedStock(order);
            order.setStockDeducted(false);
        }

        order.setStatus(OrderStatus.CANCELLED);
        flashSaleReservationService.release(order);
        couponLifecycleService.release(order, "Admin cancelled order");

        String cancellationReason = reason != null
                ? reason
                : "Order cancelled by administrator";

        saveStatusHistory(
                order,
                admin,
                previousStatus,
                OrderStatus.CANCELLED,
                cancellationReason
        );

        // Queue cancellation notification.
        notificationService.orderStatusChanged(
                order,
                previousStatus,
                OrderStatus.CANCELLED,
                cancellationReason
        );
    }

    private void restoreReservedStock(Order order) {

        List<OrderItem> items =
                orderItemRepository.findAllByOrderId(order.getId());

        Map<Long, Integer> quantitiesByProduct = new HashMap<>();

        for (OrderItem item : items) {

            if (item.getProduct() == null
                    || item.getProduct().getId() == null) {
                continue;
            }

            quantitiesByProduct.merge(
                    item.getProduct().getId(),
                    item.getQuantity(),
                    Math::addExact
            );
        }

        // Lock products in ascending ID order.
        List<Long> productIds = quantitiesByProduct.keySet()
                .stream()
                .sorted(Comparator.naturalOrder())
                .toList();

        Map<Long, Product> lockedProducts = new HashMap<>();

        for (Long productId : productIds) {

            Product product = productRepository.findByIdForUpdate(productId)
                    .orElse(null);

            if (product != null) {
                lockedProducts.put(productId, product);
            }
        }

        for (Long productId : productIds) {

            Product product = lockedProducts.get(productId);

            if (product == null) {
                continue;
            }

            try {
                int restoredStock = Math.addExact(
                        product.getStockQuantity(),
                        quantitiesByProduct.get(productId)
                );

                product.setStockQuantity(restoredStock);

            } catch (ArithmeticException exception) {
                throw new IllegalStateException(
                        "Stock quantity overflow for product " + productId,
                        exception
                );
            }
        }
    }

    private void validateStatusTransition(
            OrderStatus current,
            OrderStatus target
    ) {

        boolean valid = switch (current) {
            case PENDING ->
                    target == OrderStatus.CONFIRMED;

            case CONFIRMED ->
                    target == OrderStatus.PROCESSING;

            case PROCESSING ->
                    target == OrderStatus.SHIPPED;

            case SHIPPED ->
                    target == OrderStatus.DELIVERED;

            case DELIVERED, CANCELLED -> false;
        };

        if (!valid) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Invalid order status transition: "
                            + current + " -> " + target
            );
        }
    }

    private void saveStatusHistory(
            Order order,
            User admin,
            OrderStatus previousStatus,
            OrderStatus newStatus,
            String reason
    ) {

        OrderStatusHistory history = new OrderStatusHistory();

        history.setOrder(order);
        history.setPreviousStatus(previousStatus);
        history.setNewStatus(newStatus);
        history.setChangedBy(admin);
        history.setActorType(OrderActorType.ADMIN);
        history.setReason(
                reason != null
                        ? reason
                        : "Order status updated by administrator"
        );

        historyRepository.save(history);
    }

    private String normalizeReason(String reason) {

        if (reason == null || reason.isBlank()) {
            return null;
        }

        return reason.trim();
    }
}
