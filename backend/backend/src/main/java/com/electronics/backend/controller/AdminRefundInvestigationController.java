
package com.electronics.backend.controller;

import com.electronics.backend.dto.RefundInvestigationEventResponse;
import com.electronics.backend.dto.RefundInvestigationOpenRequest;
import com.electronics.backend.dto.RefundInvestigationNoteRequest;
import com.electronics.backend.dto.RefundInvestigationResponse;
import com.electronics.backend.dto.RefundInvestigationStatusRequest;
import jakarta.validation.constraints.NotNull;
import com.electronics.backend.enums.RefundInvestigationStatus;
import com.electronics.backend.service.RefundInvestigationService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/refund-investigations")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminRefundInvestigationController {

    private final RefundInvestigationService investigationService;

    @PostMapping("/{refundTranId}")
    @ResponseStatus(HttpStatus.CREATED)
    public RefundInvestigationResponse open(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable String refundTranId,
        @Valid @RequestBody RefundInvestigationOpenRequest request
    ) {
        return investigationService.open(
            jwt.getSubject(),
            refundTranId,
            request.reason()
        );
    }

    @PatchMapping("/{investigationId}/status")
    public RefundInvestigationResponse updateStatus(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable Long investigationId,
        @Valid @RequestBody RefundInvestigationStatusRequest request
    ) {
        return investigationService.updateStatus(
            jwt.getSubject(),
            investigationId,
            request.status()
        );
    }

    public record AssignTechnicianRequest(@NotNull Long technicianId) { }

    @PatchMapping("/{investigationId}/assignee")
    public RefundInvestigationResponse assignTechnician(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable Long investigationId,
        @Valid @RequestBody AssignTechnicianRequest request
    ) {
        return investigationService.assignTechnician(jwt.getSubject(), investigationId, request.technicianId());
    }

    @PostMapping("/{investigationId}/notes")
    @ResponseStatus(HttpStatus.CREATED)
    public void addNote(
        @AuthenticationPrincipal Jwt jwt,
        @PathVariable Long investigationId,
        @Valid @RequestBody RefundInvestigationNoteRequest request
    ) {
        investigationService.addNote(
            jwt.getSubject(),
            investigationId,
            request.note()
        );
    }

    @GetMapping("/{investigationId}/events")
    public List<RefundInvestigationEventResponse> getEvents(
        @PathVariable Long investigationId
    ) {
        return investigationService.getEvents(investigationId);
    }


    @GetMapping
    public Page<RefundInvestigationResponse> getInvestigations(
            @RequestParam(required = false)
            RefundInvestigationStatus status,

            @PageableDefault(
                    size = 20,
                    sort = "createdAt",
                    direction = Sort.Direction.DESC
            )
            Pageable pageable
    ) {
        return investigationService.getInvestigations(status, pageable);
    }
}
