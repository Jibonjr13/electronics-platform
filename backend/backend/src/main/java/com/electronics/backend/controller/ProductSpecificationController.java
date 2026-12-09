package com.electronics.backend.controller;

import com.electronics.backend.dto.ProductSpecificationRequest;
import com.electronics.backend.dto.ProductSpecificationResponse;
import com.electronics.backend.service.ProductSpecificationService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/product-specifications")
public class ProductSpecificationController {

    private final ProductSpecificationService productSpecificationService;

    public ProductSpecificationController(
            ProductSpecificationService productSpecificationService
    ) {
        this.productSpecificationService = productSpecificationService;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ProductSpecificationResponse> create(
            @Valid @RequestBody ProductSpecificationRequest request
    ) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(productSpecificationService.create(request));
    }

    @GetMapping("/product/{productId}")
    public ResponseEntity<List<ProductSpecificationResponse>> getByProduct(
            @PathVariable Long productId
    ) {
        return ResponseEntity.ok(
                productSpecificationService.getByProduct(productId)
        );
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ProductSpecificationResponse> getById(
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(
                productSpecificationService.getById(id)
        );
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ProductSpecificationResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody ProductSpecificationRequest request
    ) {
        return ResponseEntity.ok(
                productSpecificationService.update(id, request)
        );
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(
            @PathVariable Long id
    ) {
        productSpecificationService.delete(id);
        return ResponseEntity.noContent().build();
    }
}