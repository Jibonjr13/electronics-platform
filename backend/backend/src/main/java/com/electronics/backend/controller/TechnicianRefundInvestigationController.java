package com.electronics.backend.controller;

import com.electronics.backend.dto.RefundInvestigationEventResponse;
import com.electronics.backend.dto.RefundInvestigationNoteRequest;
import com.electronics.backend.dto.RefundInvestigationResponse;
import com.electronics.backend.dto.RefundInvestigationStatusRequest;
import com.electronics.backend.service.RefundInvestigationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/technician/refund-investigations")
@RequiredArgsConstructor
@PreAuthorize("hasRole('TECHNICIAN')")
public class TechnicianRefundInvestigationController {
    private final RefundInvestigationService service;

    @GetMapping
    public Page<RefundInvestigationResponse> assigned(@AuthenticationPrincipal Jwt jwt,
        @PageableDefault(size=20, sort="createdAt", direction=Sort.Direction.DESC) Pageable pageable) {
        return service.getAssignedTechnicianInvestigations(jwt.getSubject(), pageable);
    }

    @GetMapping("/{id}/events")
    public List<RefundInvestigationEventResponse> events(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        return service.getAssignedTechnicianEvents(jwt.getSubject(), id);
    }

    @PatchMapping("/{id}/status")
    public RefundInvestigationResponse updateStatus(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
        @Valid @RequestBody RefundInvestigationStatusRequest request) {
        return service.updateAssignedTechnicianStatus(jwt.getSubject(), id, request.status());
    }

    @PostMapping("/{id}/notes")
    @ResponseStatus(HttpStatus.CREATED)
    public void addNote(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id,
        @Valid @RequestBody RefundInvestigationNoteRequest request) {
        service.addAssignedTechnicianNote(jwt.getSubject(), id, request.note());
    }
}
