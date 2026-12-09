package com.electronics.backend.controller;

import com.electronics.backend.dto.ProductDiscountRequest;
import com.electronics.backend.dto.ProductDiscountResponse;
import com.electronics.backend.service.ProductDiscountService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/product-discounts")
@PreAuthorize("hasRole('ADMIN')")
public class ProductDiscountController {

    private final ProductDiscountService discountService;

    public ProductDiscountController(
            ProductDiscountService discountService
    ) {
        this.discountService = discountService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductDiscountResponse createDiscount(
            @Valid @RequestBody ProductDiscountRequest request,
            Authentication authentication
    ) {
        return discountService.createDiscount(
                request,
                authentication.getName()
        );
    }

    @GetMapping
    public List<ProductDiscountResponse> getAllDiscounts() {
        return discountService.getAllDiscounts();
    }

    @GetMapping("/{discountId}")
    public ProductDiscountResponse getDiscountById(
            @PathVariable Long discountId
    ) {
        return discountService.getDiscountById(discountId);
    }

    @GetMapping("/product/{productId}")
    public List<ProductDiscountResponse> getProductDiscountHistory(
            @PathVariable Long productId
    ) {
        return discountService.getProductDiscountHistory(productId);
    }

    @PutMapping("/{discountId}")
    public ProductDiscountResponse updateDiscount(
            @PathVariable Long discountId,
            @Valid @RequestBody ProductDiscountRequest request,
            Authentication authentication
    ) {
        return discountService.updateDiscount(
                discountId,
                request,
                authentication.getName()
        );
    }

    @PatchMapping("/{discountId}/disable")
    public ProductDiscountResponse disableDiscount(
            @PathVariable Long discountId,
            Authentication authentication
    ) {
        return discountService.disableDiscount(
                discountId,
                authentication.getName()
        );
    }
}