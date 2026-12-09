
package com.electronics.backend.service;

import com.electronics.backend.dto.CustomerOrderDetailsResponse;
import com.electronics.backend.dto.CustomerOrderSummaryResponse;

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

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CustomerOrderService {

    private static final String CANCELLATION_REASON =
            "Order cancelled by customer";

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final PaymentRepository paymentRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final CouponRedemptionLifecycleService couponLifecycleService;
    private final NotificationService notificationService;
    private final FlashSaleReservationService flashSaleReservationService;

    @Transactional(readOnly = true)
    public List<CustomerOrderSummaryResponse> getMyOrders(
            String customerEmail
    ) {

        User customer = findCustomer(customerEmail);

        return orderRepository
                .findAllByUserIdOrderByCreatedAtDesc(customer.getId())
                .stream()
                .map(order -> {
                    Payment payment = paymentRepository
                            .findByOrderId(order.getId())
                            .orElse(null);

                    return new CustomerOrderSummaryResponse(
                            order.getId(),
                            order.getOrderNumber(),
                            order.getStatus(),
                            order.getSubtotal(),
                            order.getShippingCost(),
                            order.getDiscountAmount(),
                            order.getProductDiscountAmount(),
                            order.getCouponDiscountAmount(),
                            order.getTotalAmount(),
                            order.getCurrency(),
                            payment != null
                                    ? payment.getPaymentMethod()
                                    : null,
                            payment != null
                                    ? payment.getStatus()
                                    : null,
                            order.getShippingMethodName(),
                            canCancel(order, payment),
                            order.getCreatedAt()
                    );
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public CustomerOrderDetailsResponse getOrderDetails(
            Long orderId,
            String customerEmail
    ) {

        User customer = findCustomer(customerEmail);

        Order order = orderRepository
                .findByIdAndUserId(orderId, customer.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found"
                ));

        Payment payment = paymentRepository
                .findByOrderId(orderId)
                .orElse(null);

        List<OrderItem> orderItems =
                orderItemRepository.findAllByOrderId(orderId);

        List<OrderStatusHistory> histories =
                historyRepository
                        .findAllByOrderIdOrderByCreatedAtAsc(orderId);

        CustomerOrderDetailsResponse.PaymentDetails paymentDetails = null;

        if (payment != null) {
            paymentDetails =
                    new CustomerOrderDetailsResponse.PaymentDetails(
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

        List<CustomerOrderDetailsResponse.ItemDetails> items =
                orderItems.stream()
                        .map(item ->
                                new CustomerOrderDetailsResponse.ItemDetails(
                                        item.getProduct() != null
                                                ? item.getProduct().getId()
                                                : null,
                                        item.getId(),
                                        item.getProductName(),
                                        item.getSku(),
                                        item.getProductImageUrl(),
                                        item.getUnitPrice(),
                                        item.getQuantity(),
                                        item.getLineTotal(),
                                        item.getProductDiscountAmount(),
                                        item.getCouponDiscountAmount(),
                                        item.getNetLineTotal()
                                )
                        )
                        .toList();

        List<CustomerOrderDetailsResponse.StatusHistory> statusHistory =
                histories.stream()
                        .map(history ->
                                new CustomerOrderDetailsResponse.StatusHistory(
                                        history.getPreviousStatus(),
                                        history.getNewStatus(),
                                        history.getActorType(),
                                        history.getReason(),
                                        history.getCreatedAt()
                                )
                        )
                        .toList();

        CustomerOrderDetailsResponse.ShippingAddress shippingAddress =
                new CustomerOrderDetailsResponse.ShippingAddress(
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

        return new CustomerOrderDetailsResponse(
                order.getId(),
                order.getOrderNumber(),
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
                canCancel(order, payment),
                order.getCreatedAt(),
                order.getUpdatedAt()
        );
    }

    @Transactional
    public void cancelOrder(
            Long orderId,
            String customerEmail
    ) {

        User customer = findCustomer(customerEmail);

        // Always lock the order before locking its payment.
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Order not found"
                ));

        // Never allow a customer to access another customer's order.
        if (!order.getUser().getId().equals(customer.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Order not found"
            );
        }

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

        if (!isSafePaymentForCancellation(payment)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This payment must be resolved before the order can be cancelled"
            );
        }

        if (payment.isRiskReviewRequired()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Order is under payment risk review and cannot be cancelled"
            );
        }

        // Restore stock only once.
        if (order.isStockDeducted()) {
            restoreReservedStock(order);
            order.setStockDeducted(false);
        }

        order.setStatus(OrderStatus.CANCELLED);
        flashSaleReservationService.release(order);
        couponLifecycleService.release(order, "Customer cancelled order");

        saveCancellationHistory(order, customer, previousStatus);

        // Must execute inside this transaction because NotificationService
        // requires Propagation.MANDATORY.
        notificationService.orderStatusChanged(
                order,
                previousStatus,
                OrderStatus.CANCELLED,
                CANCELLATION_REASON
        );
    }

    private User findCustomer(String email) {

        return userRepository.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Customer not found"
                ));
    }

    private boolean canCancel(
            Order order,
            Payment payment
    ) {

        if (payment == null
                || order.getStatus() == OrderStatus.SHIPPED
                || order.getStatus() == OrderStatus.DELIVERED
                || order.getStatus() == OrderStatus.CANCELLED) {
            return false;
        }

        return !payment.isRiskReviewRequired()
                && isSafePaymentForCancellation(payment);
    }

    private boolean isSafePaymentForCancellation(Payment payment) {

        return (payment.getPaymentMethod() == PaymentMethod.COD
                    && payment.getStatus() == PaymentStatus.UNPAID)
                ||
                (payment.getPaymentMethod() == PaymentMethod.ONLINE
                    && (payment.getStatus() == PaymentStatus.FAILED
                    || payment.getStatus() == PaymentStatus.CANCELLED));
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

        // Lock products in ascending ID order to reduce deadlock risk.
        List<Long> productIds = quantitiesByProduct.keySet()
                .stream()
                .sorted(Comparator.naturalOrder())
                .toList();

        Map<Long, Product> lockedProducts = new HashMap<>();

        for (Long productId : productIds) {

            Product product = productRepository
                    .findByIdForUpdate(productId)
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

    private void saveCancellationHistory(
            Order order,
            User customer,
            OrderStatus previousStatus
    ) {

        OrderStatusHistory history = new OrderStatusHistory();

        history.setOrder(order);
        history.setPreviousStatus(previousStatus);
        history.setNewStatus(OrderStatus.CANCELLED);
        history.setChangedBy(customer);
        history.setActorType(OrderActorType.CUSTOMER);
        history.setReason(CANCELLATION_REASON);

        historyRepository.save(history);
    }
}
