package com.electronics.backend.controller;

import com.electronics.backend.dto.PaymentInitiationRequest;
import com.electronics.backend.dto.PaymentInitiationResponse;
import com.electronics.backend.service.PaymentInitiationService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@PreAuthorize("hasRole('CUSTOMER')")
public class PaymentController {

    private final PaymentInitiationService paymentInitiationService;

    @PostMapping("/orders/{orderId}/initiate")
    @ResponseStatus(HttpStatus.OK)
    public PaymentInitiationResponse initiatePayment(
            @AuthenticationPrincipal Jwt jwt,

            @PathVariable
            @Positive
            Long orderId,

            @RequestHeader("Idempotency-Key")
            String idempotencyKey,

            @Valid
            @RequestBody(required = false)
            PaymentInitiationRequest request
    ) {

        Integer emiSelectedInstallment = request != null ? request.emiSelectedInstallment() : null;
        Long emiOfferId = request != null ? request.emiOfferId() : null;
        return paymentInitiationService.initiate(
                jwt.getSubject(), orderId, idempotencyKey,
                emiSelectedInstallment, emiOfferId
        );
    }
}