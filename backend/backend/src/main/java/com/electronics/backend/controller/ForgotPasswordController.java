
package com.electronics.backend.controller;

import com.electronics.backend.dto.ForgotPasswordRequest;
import com.electronics.backend.dto.ForgotPasswordResponse;
import com.electronics.backend.service.ForgotPasswordService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class ForgotPasswordController {

    private final ForgotPasswordService forgotPasswordService;

    public ForgotPasswordController(
            ForgotPasswordService forgotPasswordService
    ) {
        this.forgotPasswordService = forgotPasswordService;
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<ForgotPasswordResponse> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request
    ) {
        ForgotPasswordResponse response =
                forgotPasswordService.forgotPassword(request);

        return ResponseEntity.ok(response);
    }
}
