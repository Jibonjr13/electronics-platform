package com.electronics.backend.dto;

import java.math.BigDecimal;

public record AdminDashboardSummaryResponse(
        long totalOrders,
        long pendingOrders,
        long confirmedOrders,
        long processingOrders,
        long shippedOrders,
        long deliveredOrders,
        long cancelledOrders,
        long totalCustomers,
        long activeProducts,
        long lowStockProducts,
        BigDecimal netPaymentsReceived
) {
}