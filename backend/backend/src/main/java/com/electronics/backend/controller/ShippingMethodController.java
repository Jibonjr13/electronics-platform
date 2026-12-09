
package com.electronics.backend.controller;

import com.electronics.backend.dto.ShippingMethodRequest;
import com.electronics.backend.dto.ShippingMethodResponse;
import com.electronics.backend.service.ShippingMethodService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/shipping-methods")
public class ShippingMethodController {

    private final ShippingMethodService shippingMethodService;

    public ShippingMethodController(
            ShippingMethodService shippingMethodService
    ) {
        this.shippingMethodService = shippingMethodService;
    }

    // CUSTOMER: Get available shipping methods
    @PreAuthorize("hasRole('CUSTOMER')")
    @GetMapping
    public List<ShippingMethodResponse> getActiveMethods() {
        return shippingMethodService.getActiveMethods();
    }

    // ADMIN: Get all shipping methods
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/admin")
    public List<ShippingMethodResponse> getAllMethods() {
        return shippingMethodService.getAllMethods();
    }

    // ADMIN: Create shipping method
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ShippingMethodResponse createMethod(
            @Valid @RequestBody ShippingMethodRequest request
    ) {
        return shippingMethodService.createMethod(request);
    }

    // ADMIN: Update shipping method
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    public ShippingMethodResponse updateMethod(
            @PathVariable Long id,
            @Valid @RequestBody ShippingMethodRequest request
    ) {
        return shippingMethodService.updateMethod(id, request);
    }
}
