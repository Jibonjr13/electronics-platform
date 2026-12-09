package com.electronics.backend.controller;

import com.electronics.backend.dto.BrandRequest;
import com.electronics.backend.dto.BrandResponse;
import com.electronics.backend.dto.BrandUpdateRequest;
import com.electronics.backend.service.BrandService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/brands")
public class BrandController {

    private final BrandService brandService;

    public BrandController(BrandService brandService) {
        this.brandService = brandService;
    }

    // Create Brand
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public BrandResponse createBrand(
            @Valid @RequestBody BrandRequest request) {
        return brandService.createBrand(request);
    }

    // Get All Brands
    @GetMapping
    public List<BrandResponse> getAllBrands() {

        return brandService.getAllBrands();
    }

    // Get Brand By ID
    @GetMapping("/{id}")
    public BrandResponse getBrandById(@PathVariable Long id) {

        return brandService.getBrandById(id);
    }

    // Update Brand
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    public BrandResponse updateBrand(
            @PathVariable Long id,
            @Valid @RequestBody BrandUpdateRequest request) {
        return brandService.updateBrand(id, request);
    }

    // Delete Brand
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteBrand(@PathVariable Long id) {
        brandService.deleteBrand(id);
    }
}