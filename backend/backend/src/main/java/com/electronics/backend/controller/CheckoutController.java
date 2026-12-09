
package com.electronics.backend.controller;

import com.electronics.backend.dto.CheckoutRequest;
import com.electronics.backend.dto.CheckoutResponse;
import com.electronics.backend.dto.EmiOfferResponse;
import com.electronics.backend.service.CheckoutService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/checkout")
@RequiredArgsConstructor
@PreAuthorize("hasRole('CUSTOMER')")
public class CheckoutController {

    private final CheckoutService checkoutService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CheckoutResponse checkout(
            @AuthenticationPrincipal Jwt jwt,

            @RequestHeader("Idempotency-Key")
            String idempotencyKey,

            @Valid @RequestBody
            CheckoutRequest request
    ) {
        return checkoutService.createCheckout(
                jwt.getSubject(),
                idempotencyKey,
                request
        );
    }
    @PostMapping("/emi-offers/preview")
    public java.util.List<EmiOfferResponse> previewEmiOffers(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CheckoutRequest request
    ) {
        return checkoutService.previewEmiOffers(jwt.getSubject(), request);
    }

}
