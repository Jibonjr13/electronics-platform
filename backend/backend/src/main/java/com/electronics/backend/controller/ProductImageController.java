
package com.electronics.backend.controller;

import com.electronics.backend.dto.ProductImageRequest;
import com.electronics.backend.dto.ProductImageResponse;
import com.electronics.backend.dto.ProductImageUpdateRequest;
import com.electronics.backend.service.ProductImageService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/products")
public class ProductImageController {

    private final ProductImageService productImageService;

    public ProductImageController(
            ProductImageService productImageService) {

        this.productImageService = productImageService;
    }

    // Public: Get Images of an Active Product
    @GetMapping("/{productId}/images")
    public List<ProductImageResponse> getProductImages(
            @PathVariable Long productId) {

        return productImageService.getProductImages(productId);
    }

    // Admin: Get Images of Any Product
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/admin/{productId}/images")
    public List<ProductImageResponse> getProductImagesForAdmin(
            @PathVariable Long productId) {

        return productImageService.getProductImagesForAdmin(productId);
    }

    // Admin: Add Product Image
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{productId}/images")
    @ResponseStatus(HttpStatus.CREATED)
    public ProductImageResponse addProductImage(
            @PathVariable Long productId,
            @Valid @RequestBody ProductImageRequest request) {

        return productImageService.addProductImage(
                productId,
                request
        );
    }

    // Admin: Update Product Image
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{productId}/images/{imageId}")
    public ProductImageResponse updateProductImage(
            @PathVariable Long productId,
            @PathVariable Long imageId,
            @Valid @RequestBody ProductImageUpdateRequest request) {

        return productImageService.updateProductImage(
                productId,
                imageId,
                request
        );
    }

    // Admin: Set Primary Image
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{productId}/images/{imageId}/primary")
    public ProductImageResponse setPrimaryImage(
            @PathVariable Long productId,
            @PathVariable Long imageId) {

        return productImageService.setPrimaryImage(
                productId,
                imageId
        );
    }

    // Admin: Reorder Product Images
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{productId}/images/reorder")
    public List<ProductImageResponse> reorderProductImages(
            @PathVariable Long productId,
            @RequestBody List<Long> imageIds) {

        return productImageService.reorderProductImages(
                productId,
                imageIds
        );
    }

    // Admin: Delete Product Image
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{productId}/images/{imageId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProductImage(
            @PathVariable Long productId,
            @PathVariable Long imageId) {

        productImageService.deleteProductImage(
                productId,
                imageId
        );
    }
}
