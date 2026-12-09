package com.electronics.backend.scheduler;

import com.electronics.backend.dto.AdminLowStockProductResponse;
import com.electronics.backend.repository.ProductRepository;
import com.electronics.backend.service.AppNotificationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class LowStockNotificationScheduler {
    private final ProductRepository products;
    private final AppNotificationService notifications;
    private final int threshold;

    public LowStockNotificationScheduler(ProductRepository products, AppNotificationService notifications,
            @Value("${app.notifications.low-stock-threshold:5}") int threshold) {
        this.products = products; this.notifications = notifications; this.threshold = Math.max(0, threshold);
    }

    @Scheduled(fixedDelayString = "${app.notifications.low-stock-check-ms:900000}")
    public void notifyLowStockProducts() {
        for (AdminLowStockProductResponse product : products.findLowStockProducts(threshold, PageRequest.of(0, 100))) {
            notifications.notifyRole("ADMIN", null, "LOW_STOCK", "Low stock alert",
                    product.productName() + " has only " + product.stockQuantity() + " item(s) remaining.",
                    "/admin/products", "low-stock:" + product.productId() + ":" + java.time.LocalDate.now());
        }
    }
}
