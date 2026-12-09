
package com.electronics.backend.controller;

import com.electronics.backend.dto.CustomerOrderDetailsResponse;
import com.electronics.backend.dto.CustomerOrderSummaryResponse;
import com.electronics.backend.service.CustomerOrderService;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerOrderController {

    private final CustomerOrderService customerOrderService;

    @GetMapping
    public List<CustomerOrderSummaryResponse> getMyOrders(
            @AuthenticationPrincipal Jwt jwt
    ) {
        return customerOrderService.getMyOrders(
                jwt.getSubject()
        );
    }

    @GetMapping("/{orderId}")
    public CustomerOrderDetailsResponse getOrderDetails(
            @PathVariable Long orderId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return customerOrderService.getOrderDetails(
                orderId,
                jwt.getSubject()
        );
    }

    @PostMapping("/{orderId}/cancel")
    public ResponseEntity<Void> cancelOrder(
            @PathVariable Long orderId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        customerOrderService.cancelOrder(
                orderId,
                jwt.getSubject()
        );

        return ResponseEntity.noContent().build();
    }
}
