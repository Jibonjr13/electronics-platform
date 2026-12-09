
package com.electronics.backend.controller;

import com.electronics.backend.dto.AdminOrderDetailsResponse;
import com.electronics.backend.dto.AdminOrderStatusUpdateRequest;
import com.electronics.backend.dto.AdminOrderSummaryResponse;
import com.electronics.backend.enums.OrderStatus;
import com.electronics.backend.service.AdminOrderService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/admin/orders")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminOrderController {

    private final AdminOrderService adminOrderService;

    @GetMapping
    public Page<AdminOrderSummaryResponse> getAllOrders(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate fromDate,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate toDate,
            @RequestParam(defaultValue = "newest") String sort
    ) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.max(1, Math.min(size, 100));

        Sort.Direction direction = switch (sort.toLowerCase()) {
            case "newest" -> Sort.Direction.DESC;
            case "oldest" -> Sort.Direction.ASC;
            default -> throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.BAD_REQUEST,
                    "Sort must be either newest or oldest"
            );
        };

        Pageable pageable = PageRequest.of(
                safePage,
                safeSize,
                Sort.by(direction, "createdAt")
                        .and(Sort.by(direction, "id"))
        );

        return adminOrderService.getAllOrders(
                pageable,
                search,
                status,
                fromDate,
                toDate
        );
    }

    @GetMapping("/{orderId}")
    public AdminOrderDetailsResponse getOrderDetails(
            @PathVariable Long orderId
    ) {
        return adminOrderService.getOrderDetails(orderId);
    }

    @PatchMapping("/{orderId}/status")
    public ResponseEntity<Void> updateOrderStatus(
            @PathVariable Long orderId,
            @Valid @RequestBody AdminOrderStatusUpdateRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        adminOrderService.updateOrderStatus(
                orderId,
                request,
                jwt.getSubject()
        );

        return ResponseEntity.noContent().build();
    }
}
