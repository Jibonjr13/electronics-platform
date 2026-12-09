package com.electronics.backend.controller;

import com.electronics.backend.dto.CategorySpecificationRequest;
import com.electronics.backend.dto.CategorySpecificationResponse;
import com.electronics.backend.service.CategorySpecificationService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/category-specifications")
public class CategorySpecificationController {

    private final CategorySpecificationService categorySpecificationService;

    public CategorySpecificationController(
            CategorySpecificationService categorySpecificationService
    ) {
        this.categorySpecificationService = categorySpecificationService;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CategorySpecificationResponse> create(
            @Valid @RequestBody CategorySpecificationRequest request
    ) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(categorySpecificationService.create(request));
    }

    @GetMapping("/category/{categoryId}")
    public ResponseEntity<List<CategorySpecificationResponse>> getByCategory(
            @PathVariable Long categoryId
    ) {
        return ResponseEntity.ok(
                categorySpecificationService.getByCategory(categoryId)
        );
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CategorySpecificationResponse> getById(
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(
                categorySpecificationService.getById(id)
        );
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<CategorySpecificationResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody CategorySpecificationRequest request
    ) {
        return ResponseEntity.ok(
                categorySpecificationService.update(id, request)
        );
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(
            @PathVariable Long id
    ) {
        categorySpecificationService.delete(id);
        return ResponseEntity.noContent().build();
    }
}