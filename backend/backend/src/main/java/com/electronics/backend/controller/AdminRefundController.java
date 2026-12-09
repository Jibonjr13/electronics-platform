
package com.electronics.backend.controller;

import com.electronics.backend.dto.RefundRequest;
import com.electronics.backend.dto.RefundResponse;
import com.electronics.backend.service.RefundReconciliationService;
import com.electronics.backend.service.RefundService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminRefundController {

    private final RefundService refundService;
    private final RefundReconciliationService reconciliationService;

    @PostMapping("/orders/{orderId}/refunds")
    @ResponseStatus(HttpStatus.CREATED)
    public RefundResponse requestRefund(
        @PathVariable Long orderId,
        @RequestHeader("Idempotency-Key") String idempotencyKey,
        @Valid @RequestBody RefundRequest request
    ) {
        return refundService.requestRefund(
            orderId,
            request,
            idempotencyKey
        );
    }

    @PostMapping("/refunds/{refundTranId}/reconcile")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reconcileRefund(
        @PathVariable String refundTranId
    ) {
        reconciliationService.reconcile(refundTranId);
    }
}
