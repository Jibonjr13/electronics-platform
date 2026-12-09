
package com.electronics.backend.service;

import com.electronics.backend.entity.Order;
import com.electronics.backend.enums.OrderStatus;
import com.electronics.backend.repository.OrderRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class OrderExpiryScheduler {

    private final OrderRepository orderRepository;
    private final OrderExpiryService orderExpiryService;

    @Scheduled(fixedDelayString =
            "${order.expiry.fixed-delay-ms:60000}")
    public void expirePendingOrders() {

        List<Order> expiredOrders =
                orderRepository
                        .findTop100ByStatusAndExpiresAtBeforeOrderByExpiresAtAsc(
                                OrderStatus.PENDING,
                                LocalDateTime.now()
                        );

        for (Order order : expiredOrders) {

            try {
                orderExpiryService.expireOrder(order.getId());

            } catch (Exception exception) {

                // Continue processing other orders.
                // Do not log customer or payment information.
                log.error(
                        "Could not process expiry for order ID {}",
                        order.getId()
                );
            }
        }
    }
}
