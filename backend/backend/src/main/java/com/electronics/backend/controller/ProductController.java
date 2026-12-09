
package com.electronics.backend.controller;

import com.electronics.backend.dto.ProductRequest;
import com.electronics.backend.dto.ProductResponse;
import com.electronics.backend.dto.ProductUpdateRequest;
import com.electronics.backend.dto.ProductPatchRequest;
import com.electronics.backend.dto.ProductPageResponse;
import com.electronics.backend.service.ProductService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    // Admin: Create Product
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse createProduct(
            @Valid @RequestBody ProductRequest request) {

        return productService.createProduct(request);
    }

    // Public: Get All Active Products
    @GetMapping
    public List<ProductResponse> getAllProducts() {
        return productService.getAllProducts();
    }

    // Public: Get Active Product By ID
    @GetMapping("/{id}")
    public ProductResponse getProductById(@PathVariable Long id) {
        return productService.getProductById(id);
    }

    // Admin: Get All Products
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/admin")
    public List<ProductResponse> getAllProductsForAdmin() {
        return productService.getAllProductsForAdmin();
    }

    // Admin: Get Product By ID
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/admin/{id}")
    public ProductResponse getProductByIdForAdmin(@PathVariable Long id) {
        return productService.getProductByIdForAdmin(id);
    }

    // Admin: Update Complete Product
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    public ProductResponse updateProduct(
            @PathVariable Long id,
            @Valid @RequestBody ProductUpdateRequest request) {

        return productService.updateProduct(id, request);
    }

    // Admin: Partially Update Product
    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/{id}")
    public ProductResponse patchProduct(
            @PathVariable Long id,
            @RequestBody ProductPatchRequest request) {

        return productService.patchProduct(id, request);
    }

    // Admin: Soft Delete Product
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProduct(@PathVariable Long id) {
        productService.deleteProduct(id);
    }

    // Public: Search, Filter, Sort and Paginate Products
    @GetMapping("/search")
    public ProductPageResponse searchProducts(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long brandId,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Boolean inStock,
            @RequestParam(defaultValue = "newest") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDirection,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size,
            @RequestParam Map<String, String> allParams
    ) {

        Map<String, String> specifications = new HashMap<>();

        allParams.forEach((key, value) -> {
            if (key.startsWith("spec.")) {
                specifications.put(key.substring(5), value);
            }
        });

        return productService.searchProducts(
                keyword,
                categoryId,
                brandId,
                minPrice,
                maxPrice,
                inStock,
                sortBy,
                sortDirection,
                page,
                size,
                specifications
        );
    }
}
