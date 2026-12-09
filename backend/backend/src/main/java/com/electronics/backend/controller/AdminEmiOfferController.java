
package com.electronics.backend.controller;

import com.electronics.backend.dto.*;
import com.electronics.backend.service.EmiOfferService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/emi-offers")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminEmiOfferController {

    private final EmiOfferService service;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EmiOfferResponse create(
            @Valid @RequestBody EmiOfferRequest r,
            Authentication a
    ) {
        return service.create(r, a.getName());
    }

    @GetMapping
    public List<EmiOfferResponse> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    public EmiOfferResponse get(@PathVariable Long id) {
        return service.get(id);
    }

    @PutMapping("/{id}")
    public EmiOfferResponse update(
            @PathVariable Long id,
            @Valid @RequestBody EmiOfferRequest r,
            Authentication a
    ) {
        return service.update(id, r, a.getName());
    }

    @PatchMapping("/{id}/status")
    public EmiOfferResponse status(
            @PathVariable Long id,
            @Valid @RequestBody EmiOfferStatusRequest r,
            Authentication a
    ) {
        return service.updateStatus(id, r, a.getName());
    }
}
