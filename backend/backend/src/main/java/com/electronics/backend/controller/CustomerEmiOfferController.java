
package com.electronics.backend.controller;

import com.electronics.backend.dto.EmiOfferResponse;
import com.electronics.backend.service.EmiOfferService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/customer/orders/{orderId}/emi-offers")
@RequiredArgsConstructor
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerEmiOfferController {

    private final EmiOfferService service;

    @GetMapping
    public List<EmiOfferResponse> eligible(
            @PathVariable Long orderId,
            Authentication authentication
    ) {
        return service.eligible(orderId, authentication.getName());
    }
}
