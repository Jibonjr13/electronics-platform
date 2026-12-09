package com.electronics.backend.controller;

import com.electronics.backend.dto.*;
import com.electronics.backend.service.AdminCouponService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/coupons")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminCouponController {

    private final AdminCouponService couponService;

    // CREATE
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CouponResponse createCoupon(
            @Valid @RequestBody CouponCreateRequest request,
            Authentication authentication
    ) {
        return couponService.createCoupon(
                request,
                authentication.getName()
        );
    }

    // GET ALL
    @GetMapping
    public List<CouponResponse> getAllCoupons() {
        return couponService.getAllCoupons();
    }

    // GET DETAILS
    @GetMapping("/{couponId}")
    public CouponResponse getCoupon(
            @PathVariable Long couponId
    ) {
        return couponService.getCoupon(couponId);
    }

    // UPDATE
    @PutMapping("/{couponId}")
    public CouponResponse updateCoupon(
            @PathVariable Long couponId,
            @Valid @RequestBody CouponUpdateRequest request,
            Authentication authentication
    ) {
        return couponService.updateCoupon(
                couponId,
                request,
                authentication.getName()
        );
    }

    // STATUS UPDATE
    @PatchMapping("/{couponId}/status")
    public CouponResponse updateCouponStatus(
            @PathVariable Long couponId,
            @Valid @RequestBody CouponStatusUpdateRequest request,
            Authentication authentication
    ) {
        return couponService.updateCouponStatus(
                couponId,
                request,
                authentication.getName()
        );
    }
}