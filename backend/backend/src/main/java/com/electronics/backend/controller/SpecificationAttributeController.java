package com.electronics.backend.controller;

import com.electronics.backend.dto.SpecificationAttributeRequest;
import com.electronics.backend.dto.SpecificationAttributeResponse;
import com.electronics.backend.service.SpecificationAttributeService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/specification-attributes")
public class SpecificationAttributeController {

    private final SpecificationAttributeService attributeService;

    public SpecificationAttributeController(
            SpecificationAttributeService attributeService
    ) {
        this.attributeService = attributeService;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SpecificationAttributeResponse> create(
            @Valid @RequestBody SpecificationAttributeRequest request
    ) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(attributeService.create(request));
    }

    @GetMapping
    public ResponseEntity<List<SpecificationAttributeResponse>> getAllActive() {
        return ResponseEntity.ok(attributeService.getAllActive());
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SpecificationAttributeResponse> getById(
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(attributeService.getById(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SpecificationAttributeResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody SpecificationAttributeRequest request
    ) {
        return ResponseEntity.ok(attributeService.update(id, request));
    }

    @PatchMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deactivate(
            @PathVariable Long id
    ) {
        attributeService.deactivate(id);
        return ResponseEntity.noContent().build();
    }
}