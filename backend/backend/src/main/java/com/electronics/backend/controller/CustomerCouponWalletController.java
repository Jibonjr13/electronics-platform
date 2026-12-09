package com.electronics.backend.controller;

import com.electronics.backend.dto.CollectVoucherRequest;
import com.electronics.backend.dto.CustomerVoucherResponse;
import com.electronics.backend.enums.CustomerVoucherStatus;
import com.electronics.backend.service.CustomerCouponWalletService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/customer/vouchers")
@RequiredArgsConstructor
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerCouponWalletController {

    private final CustomerCouponWalletService walletService;

    @PostMapping("/collect")
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerVoucherResponse collectVoucher(
            Authentication authentication,
            @Valid @RequestBody CollectVoucherRequest request
    ) {

        return walletService.collectVoucher(
                authentication.getName(),
                request
        );
    }

    @GetMapping
    public List<CustomerVoucherResponse> getMyVouchers(
            Authentication authentication,
            @RequestParam(required = false)
            CustomerVoucherStatus status
    ) {

        return walletService.getMyVouchers(
                authentication.getName(),
                status
        );
    }
}