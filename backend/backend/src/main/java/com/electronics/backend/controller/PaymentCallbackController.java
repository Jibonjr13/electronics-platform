
package com.electronics.backend.controller;

import com.electronics.backend.service.PaymentCallbackReconciliationService;
import com.electronics.backend.service.PaymentVerificationService;

import lombok.RequiredArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments/sslcommerz")
@RequiredArgsConstructor
public class PaymentCallbackController {

    private final PaymentVerificationService verificationService;
    private final PaymentCallbackReconciliationService reconciliationService;

    // Successful Payment Callback
    @PostMapping("/success")
    public ResponseEntity<String> success(
            @RequestParam("tran_id") String tranId,
            @RequestParam("val_id") String valId
    ) {

        verificationService.verify(tranId, valId);

        return ResponseEntity.ok(
                "Payment verification completed"
        );
    }

    // Failed Payment Callback
    @PostMapping("/fail")
    public ResponseEntity<String> fail(
            @RequestParam("tran_id") String tranId
    ) {

        reconciliationService.reconcile(tranId);

        return ResponseEntity.ok(
                "Payment failure notification processed"
        );
    }

    // Cancelled Payment Callback
    @PostMapping("/cancel")
    public ResponseEntity<String> cancel(
            @RequestParam("tran_id") String tranId
    ) {

        reconciliationService.reconcile(tranId);

        return ResponseEntity.ok(
                "Payment cancellation notification processed"
        );
    }

    // Instant Payment Notification
    @PostMapping("/ipn")
    public ResponseEntity<String> ipn(
            @RequestParam("tran_id") String tranId,
            @RequestParam("val_id") String valId
    ) {

        verificationService.verify(tranId, valId);

        return ResponseEntity.ok(
                "IPN verification completed"
        );
    }
}
