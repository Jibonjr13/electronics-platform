
package com.electronics.backend.service;

import com.electronics.backend.entity.Order;
import com.electronics.backend.entity.OrderItem;
import com.electronics.backend.entity.OrderStatusHistory;
import com.electronics.backend.entity.Payment;
import com.electronics.backend.entity.Product;

import com.electronics.backend.enums.OrderActorType;
import com.electronics.backend.enums.OrderStatus;
import com.electronics.backend.enums.PaymentStatus;

import com.electronics.backend.repository.OrderItemRepository;
import com.electronics.backend.repository.OrderRepository;
import com.electronics.backend.repository.OrderStatusHistoryRepository;
import com.electronics.backend.repository.PaymentRepository;
import com.electronics.backend.repository.ProductRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class OrderExpiryService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderStatusHistoryRepository historyRepository;
    private final PaymentRepository paymentRepository;
    private final ProductRepository productRepository;
    private final CouponRedemptionLifecycleService couponLifecycleService;
    private final FlashSaleReservationService flashSaleReservationService;

    @Transactional
    public void expireOrder(Long orderId) {

        // 1. Lock order first.
        Order order = orderRepository.findByIdForUpdate(orderId)
                .orElse(null);

        if (order == null) {
            return;
        }

        // 2. Recheck eligibility after acquiring the lock.
        if (order.getStatus() != OrderStatus.PENDING
                || order.getExpiresAt() == null
                || order.getExpiresAt().isAfter(LocalDateTime.now())
                || !order.isStockDeducted()) {
            return;
        }

        // 3. Lock payment after order.
        Payment payment = paymentRepository.findByOrderIdForUpdate(orderId)
                .orElse(null);

        if (payment == null) {
            return;
        }

        // Never expire an already paid order.
        // Risk-review payments must remain available for manual review.
        if (payment.getStatus() == PaymentStatus.PAID
                || payment.isRiskReviewRequired()) {
            return;
        }

        // 4. Read immutable order item snapshots.
        List<OrderItem> orderItems =
                orderItemRepository.findAllByOrderId(orderId);

        // Aggregate quantities by product ID.
        Map<Long, Integer> quantitiesByProduct = new HashMap<>();

        for (OrderItem item : orderItems) {

            if (item.getProduct() == null
                    || item.getProduct().getId() == null) {
                // Product was deleted; its stock no longer exists.
                continue;
            }

            Long productId = item.getProduct().getId();

            quantitiesByProduct.merge(
                    productId,
                    item.getQuantity(),
                    Math::addExact
            );
        }

        // 5. Lock products in ascending ID order.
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

        // 6. Restore reserved stock.
        for (Long productId : productIds) {

            Product product = lockedProducts.get(productId);

            if (product == null) {
                continue;
            }

            int quantity = quantitiesByProduct.get(productId);

            int restoredStock;

            try {
                restoredStock = Math.addExact(
                        product.getStockQuantity(),
                        quantity
                );
            } catch (ArithmeticException exception) {
                throw new IllegalStateException(
                        "Stock quantity overflow for product " + productId,
                        exception
                );
            }

            product.setStockQuantity(restoredStock);
        }

        // 7. Cancel the expired order.
        OrderStatus previousStatus = order.getStatus();

        order.setStatus(OrderStatus.CANCELLED);
        order.setStockDeducted(false);
        flashSaleReservationService.release(order);
        couponLifecycleService.release(order, "Online payment session expired");

        // 8. Record status history.
        OrderStatusHistory history = new OrderStatusHistory();

        history.setOrder(order);
        history.setPreviousStatus(previousStatus);
        history.setNewStatus(OrderStatus.CANCELLED);
        history.setChangedBy(null);
        history.setActorType(OrderActorType.SYSTEM);
        history.setReason(
                "Order expired before payment confirmation; reserved stock released"
        );

        historyRepository.save(history);

        // IMPORTANT:
        // Payment remains unchanged here.
        // A gateway transaction may still complete after order expiry.
        // Reconciliation must determine its actual payment status.
    }
}
