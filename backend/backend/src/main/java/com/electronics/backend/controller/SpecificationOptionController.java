package com.electronics.backend.controller;

import com.electronics.backend.dto.SpecificationOptionRequest;
import com.electronics.backend.dto.SpecificationOptionResponse;
import com.electronics.backend.service.SpecificationOptionService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/specification-options")
public class SpecificationOptionController {

    private final SpecificationOptionService optionService;

    public SpecificationOptionController(
            SpecificationOptionService optionService
    ) {
        this.optionService = optionService;
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SpecificationOptionResponse> create(
            @Valid @RequestBody SpecificationOptionRequest request
    ) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(optionService.create(request));
    }

    @GetMapping("/attribute/{attributeId}")
    public ResponseEntity<List<SpecificationOptionResponse>> getByAttribute(
            @PathVariable Long attributeId
    ) {
        return ResponseEntity.ok(optionService.getByAttribute(attributeId));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SpecificationOptionResponse> update(
            @PathVariable Long id,
            @Valid @RequestBody SpecificationOptionRequest request
    ) {
        return ResponseEntity.ok(optionService.update(id, request));
    }
}