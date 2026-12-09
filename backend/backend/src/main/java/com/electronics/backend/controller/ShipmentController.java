
package com.electronics.backend.controller;

import com.electronics.backend.dto.CreateShipmentRequest;
import com.electronics.backend.dto.ShipmentResponse;
import com.electronics.backend.dto.ShipmentTrackingEventResponse;
import com.electronics.backend.dto.UpdateShipmentStatusRequest;
import com.electronics.backend.service.ShipmentService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class ShipmentController {

    private final ShipmentService shipmentService;

    public ShipmentController(ShipmentService shipmentService) {
        this.shipmentService = shipmentService;
    }

    // ADMIN: Create shipment for an order
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/api/admin/orders/{orderId}/shipment")
    @ResponseStatus(HttpStatus.CREATED)
    public ShipmentResponse createShipment(
            @PathVariable Long orderId,
            @Valid @RequestBody CreateShipmentRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return shipmentService.createShipment(
                orderId,
                request,
                jwt.getSubject()
        );
    }

    // ADMIN: View shipment and tracking history
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/api/admin/orders/{orderId}/shipment")
    public ShipmentResponse getAdminShipment(
            @PathVariable Long orderId
    ) {
        return shipmentService.getAdminShipment(orderId);
    }

    // ADMIN: Update shipment tracking status
    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/api/admin/orders/{orderId}/shipment/status")
    public ShipmentResponse updateShipmentStatus(
            @PathVariable Long orderId,
            @Valid @RequestBody UpdateShipmentStatusRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return shipmentService.updateShipmentStatus(
                orderId,
                request,
                jwt.getSubject()
        );
    }

    // CUSTOMER: View own shipment
    @PreAuthorize("hasRole('CUSTOMER')")
    @GetMapping("/api/orders/{orderId}/shipment")
    public ShipmentResponse getCustomerShipment(
            @PathVariable Long orderId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return shipmentService.getCustomerShipment(
                orderId,
                jwt.getSubject()
        );
    }

    // CUSTOMER: View own shipment tracking history
    @PreAuthorize("hasRole('CUSTOMER')")
    @GetMapping("/api/orders/{orderId}/shipment/tracking")
    public List<ShipmentTrackingEventResponse> getTrackingHistory(
            @PathVariable Long orderId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return shipmentService.getTrackingHistory(
                orderId,
                jwt.getSubject()
        );
    }
}
