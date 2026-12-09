package com.electronics.backend.service;

import com.electronics.backend.dto.AdminDashboardSummaryResponse;
import com.electronics.backend.dto.AdminLowStockProductResponse;
import com.electronics.backend.dto.AdminOrderSummaryResponse;
import com.electronics.backend.dto.AdminTopSellingProductResponse;
import com.electronics.backend.enums.OrderStatus;
import com.electronics.backend.repository.OrderItemRepository;
import com.electronics.backend.repository.OrderRepository;
import com.electronics.backend.repository.PaymentRepository;
import com.electronics.backend.repository.ProductRepository;
import com.electronics.backend.repository.UserRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminDashboardService {

    private final OrderRepository orderRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final PaymentRepository paymentRepository;
    private final OrderItemRepository orderItemRepository;

    @Value("${app.dashboard.low-stock-threshold:5}")
    private int lowStockThreshold;

    public AdminDashboardSummaryResponse getSummary() {

        Map<OrderStatus, Long> orderCounts = new EnumMap<>(OrderStatus.class);

        for (Object[] result : orderRepository.countOrdersByStatus()) {
            OrderStatus status = (OrderStatus) result[0];
            Long count = (Long) result[1];

            orderCounts.put(status, count);
        }

        long totalOrders = orderCounts.values()
                .stream()
                .mapToLong(Long::longValue)
                .sum();

        long totalCustomers =
                userRepository.countUsersByRoleName("CUSTOMER");

        long activeProducts =
                productRepository.countByIsActiveTrue();

        long lowStockProducts =
                productRepository.countByIsActiveTrueAndStockQuantityLessThanEqual(
                        lowStockThreshold
                );

        BigDecimal netPaymentsReceived =
                paymentRepository.getNetPaymentsReceived();

        return new AdminDashboardSummaryResponse(
                totalOrders,
                getCount(orderCounts, OrderStatus.PENDING),
                getCount(orderCounts, OrderStatus.CONFIRMED),
                getCount(orderCounts, OrderStatus.PROCESSING),
                getCount(orderCounts, OrderStatus.SHIPPED),
                getCount(orderCounts, OrderStatus.DELIVERED),
                getCount(orderCounts, OrderStatus.CANCELLED),
                totalCustomers,
                activeProducts,
                lowStockProducts,
                netPaymentsReceived
        );
    }

    public List<AdminOrderSummaryResponse> getRecentOrders(int pageSize) {

        return orderRepository.findRecentOrders(
                PageRequest.of(0, pageSize)
        );
    }

    public List<AdminTopSellingProductResponse> getTopSellingProducts(
            int pageSize
    ) {

        List<OrderStatus> excludedStatuses = List.of(
                OrderStatus.PENDING,
                OrderStatus.CANCELLED
        );

        return orderItemRepository.findTopSellingProducts(
                excludedStatuses,
                PageRequest.of(0, pageSize)
        );
    }

    public List<AdminLowStockProductResponse> getLowStockProducts(
            int page,
            int size
    ) {

        return productRepository.findLowStockProducts(
                lowStockThreshold,
                PageRequest.of(page, size)
        );
    }

    private long getCount(
            Map<OrderStatus, Long> counts,
            OrderStatus status
    ) {
        return counts.getOrDefault(status, 0L);
    }
}