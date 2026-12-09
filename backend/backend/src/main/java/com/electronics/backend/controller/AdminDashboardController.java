package com.electronics.backend.controller;

import com.electronics.backend.dto.AdminDashboardSummaryResponse;
import com.electronics.backend.dto.AdminLowStockProductResponse;
import com.electronics.backend.dto.AdminOrderSummaryResponse;
import com.electronics.backend.dto.AdminTopSellingProductResponse;
import com.electronics.backend.service.AdminDashboardService;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminDashboardController {

    private final AdminDashboardService dashboardService;

    @GetMapping("/summary")
    public ResponseEntity<AdminDashboardSummaryResponse> getSummary() {

        return ResponseEntity.ok(
                dashboardService.getSummary()
        );
    }

    @GetMapping("/recent-orders")
    public ResponseEntity<List<AdminOrderSummaryResponse>> getRecentOrders(
            @RequestParam(defaultValue = "10") int size
    ) {

        validateSize(size);

        return ResponseEntity.ok(
                dashboardService.getRecentOrders(size)
        );
    }

    @GetMapping("/top-selling-products")
    public ResponseEntity<List<AdminTopSellingProductResponse>>
    getTopSellingProducts(
            @RequestParam(defaultValue = "10") int size
    ) {

        validateSize(size);

        return ResponseEntity.ok(
                dashboardService.getTopSellingProducts(size)
        );
    }

    @GetMapping("/low-stock-products")
    public ResponseEntity<List<AdminLowStockProductResponse>>
    getLowStockProducts(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size
    ) {

        if (page < 0) {
            throw new IllegalArgumentException("Page cannot be negative");
        }

        validateSize(size);

        return ResponseEntity.ok(
                dashboardService.getLowStockProducts(page, size)
        );
    }

    private void validateSize(int size) {

        if (size < 1 || size > 100) {
            throw new IllegalArgumentException(
                    "Size must be between 1 and 100"
            );
        }
    }
}