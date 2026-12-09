
package com.electronics.backend.service;

import com.electronics.backend.dto.RefundInvestigationEventResponse;
import com.electronics.backend.dto.RefundInvestigationResponse;
import com.electronics.backend.entity.PaymentTransaction;
import com.electronics.backend.entity.RefundInvestigation;
import com.electronics.backend.entity.RefundInvestigationEvent;
import com.electronics.backend.entity.User;
import com.electronics.backend.enums.PaymentTransactionStatus;
import com.electronics.backend.enums.PaymentTransactionType;
import com.electronics.backend.enums.RefundInvestigationStatus;
import com.electronics.backend.repository.PaymentTransactionRepository;
import com.electronics.backend.repository.RefundInvestigationEventRepository;
import com.electronics.backend.repository.RefundInvestigationRepository;
import com.electronics.backend.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;


import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RefundInvestigationService {

    private final PaymentTransactionRepository transactionRepository;
    private final RefundInvestigationRepository investigationRepository;
    private final RefundInvestigationEventRepository eventRepository;
    private final UserRepository userRepository;
    private final AppNotificationService appNotificationService;

    @Transactional
    public RefundInvestigationResponse open(
        String adminEmail,
        String refundTranId,
        String reason
    ) {

        User admin = findAdmin(adminEmail);

        PaymentTransaction transaction = transactionRepository
            .findByTranIdForUpdate(refundTranId)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Refund transaction not found"
            ));

        if (
            transaction.getTransactionType()
                != PaymentTransactionType.REFUND
        ) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Transaction is not a refund"
            );
        }

        if (
            transaction.getStatus()
                != PaymentTransactionStatus.INITIATED
            || transaction.getRefundRefId() != null
        ) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Only unresolved refund transactions can be investigated"
            );
        }

        if (investigationRepository
            .findByPaymentTransaction_Id(transaction.getId())
            .isPresent()) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "An investigation already exists for this refund"
            );
        }

        RefundInvestigation investigation =
            new RefundInvestigation();

        investigation.setPaymentTransaction(transaction);
        investigation.setOpenedBy(admin);
        investigation.setStatus(RefundInvestigationStatus.OPEN);
        investigation.setReason(reason);

        investigationRepository.saveAndFlush(investigation);

        addEvent(
            investigation,
            admin,
            "OPENED",
            reason
        );

        return toResponse(investigation);
    }

    @Transactional
    public RefundInvestigationResponse updateStatus(
        String adminEmail,
        Long investigationId,
        RefundInvestigationStatus newStatus
    ) {

        User admin = findAdmin(adminEmail);

        RefundInvestigation investigation =
            investigationRepository.findByIdForUpdate(investigationId)
                .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Investigation not found"
                ));

        RefundInvestigationStatus oldStatus =
            investigation.getStatus();

        if (oldStatus == RefundInvestigationStatus.CLOSED) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Closed investigations cannot be changed"
            );
        }

        if (newStatus == oldStatus) {
            return toResponse(investigation);
        }

        investigation.setStatus(newStatus);

        if (newStatus == RefundInvestigationStatus.CLOSED) {
            investigation.setClosedAt(LocalDateTime.now());
        }

        addEvent(
            investigation,
            admin,
            "STATUS_CHANGED",
            oldStatus + " -> " + newStatus
        );

        return toResponse(investigation);
    }

    @Transactional
    public RefundInvestigationResponse assignTechnician(String adminEmail, Long investigationId, Long technicianId) {
        User admin = findAdmin(adminEmail);
        RefundInvestigation investigation = investigationRepository.findByIdForUpdate(investigationId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Investigation not found"));
        if (investigation.getStatus() == RefundInvestigationStatus.CLOSED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Closed investigations cannot be assigned");
        }
        User technician = userRepository.findByIdWithRoles(technicianId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Technician not found"));
        if (technician.getAccountStatus() != com.electronics.backend.enums.AccountStatus.ACTIVE
            || technician.getRoles().stream().noneMatch(role -> "TECHNICIAN".equals(role.getName()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An active TECHNICIAN account is required");
        }
        Long previousId = investigation.getAssignedTo() == null ? null : investigation.getAssignedTo().getId();
        if (java.util.Objects.equals(previousId, technicianId)) return toResponse(investigation);
        investigation.setAssignedTo(technician);
        Long assignmentEventId = addEvent(investigation, admin, "ASSIGNED", "Assigned to " + technician.getEmail());
        if (previousId != null) appNotificationService.create(previousId, admin.getId(), "TECHNICIAN_ASSIGNMENT",
            "Refund investigation reassigned", "Refund investigation " + investigation.getId() + " is no longer assigned to you.",
            "/notifications", "refund-investigation-unassigned:" + assignmentEventId);
        appNotificationService.create(technician.getId(), admin.getId(), "TECHNICIAN_ASSIGNMENT",
            "Refund investigation assigned to you",
            "You are responsible for refund investigation " + investigation.getId() + ".",
            "/technician/refund-investigations/" + investigation.getId(),
            "refund-investigation-assigned:" + assignmentEventId);
        return toResponse(investigation);
    }

    @Transactional
    public void addNote(
        String adminEmail,
        Long investigationId,
        String note
    ) {

        User admin = findAdmin(adminEmail);

        RefundInvestigation investigation =
            investigationRepository.findByIdForUpdate(investigationId)
                .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Investigation not found"
                ));

        if (investigation.getStatus()
            == RefundInvestigationStatus.CLOSED) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Cannot add notes to a closed investigation"
            );
        }

        addEvent(
            investigation,
            admin,
            "NOTE_ADDED",
            note
        );
    }

    @Transactional(readOnly = true)
    public List<RefundInvestigationEventResponse> getEvents(
        Long investigationId
    ) {

        if (!investigationRepository.existsById(investigationId)) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Investigation not found"
            );
        }

        return eventRepository
            .findAllByInvestigation_IdOrderByCreatedAtAsc(
                investigationId
            )
            .stream()
            .map(event -> new RefundInvestigationEventResponse(
                event.getId(),
                event.getEventType(),
                event.getNote(),
                event.getActor().getEmail(),
                event.getCreatedAt()
            ))
            .toList();
    }

    private User findAdmin(String email) {
        return userRepository.findByEmail(email)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Authenticated user not found"
            ));
    }

    private Long addEvent(
        RefundInvestigation investigation,
        User actor,
        String eventType,
        String note
    ) {

        RefundInvestigationEvent event =
            new RefundInvestigationEvent();

        event.setInvestigation(investigation);
        event.setActor(actor);
        event.setEventType(eventType);
        event.setNote(note);

        return eventRepository.saveAndFlush(event).getId();
    }

    private RefundInvestigationResponse toResponse(
        RefundInvestigation investigation
    ) {

        PaymentTransaction transaction =
            investigation.getPaymentTransaction();

        return new RefundInvestigationResponse(
            investigation.getId(),
            transaction.getId(),
            transaction.getTranId(),
            transaction.getPayment().getOrder().getOrderNumber(),
            investigation.getReason(),
            investigation.getStatus(),
            investigation.getOpenedBy().getEmail(),
            investigation.getAssignedTo() == null
                ? null
                : investigation.getAssignedTo().getEmail(),
            investigation.getCreatedAt(),
            investigation.getUpdatedAt(),
            investigation.getClosedAt()
        );
    }

    @Transactional(readOnly = true)
    public Page<RefundInvestigationResponse> getAssignedTechnicianInvestigations(String technicianEmail, Pageable pageable) {
        User technician = findTechnician(technicianEmail);
        return investigationRepository.findAllByAssignedTo_IdOrderByCreatedAtDesc(technician.getId(), pageable).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public List<RefundInvestigationEventResponse> getAssignedTechnicianEvents(String technicianEmail, Long investigationId) {
        User technician = findTechnician(technicianEmail);
        ensureAssigned(technician.getId(), investigationId);
        return eventRepository.findAllByInvestigation_IdOrderByCreatedAtAsc(investigationId).stream()
            .map(event -> new RefundInvestigationEventResponse(event.getId(), event.getEventType(), event.getNote(), event.getActor().getEmail(), event.getCreatedAt())).toList();
    }

    @Transactional
    public RefundInvestigationResponse updateAssignedTechnicianStatus(String technicianEmail, Long investigationId, RefundInvestigationStatus newStatus) {
        User technician = findTechnician(technicianEmail);
        RefundInvestigation investigation = investigationRepository.findByIdForUpdate(investigationId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Investigation not found"));
        if (!java.util.Objects.equals(investigation.getAssignedTo() == null ? null : investigation.getAssignedTo().getId(), technician.getId()))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Assigned investigation not found");
        if (investigation.getStatus() == RefundInvestigationStatus.CLOSED) throw new ResponseStatusException(HttpStatus.CONFLICT, "Closed investigations cannot be changed");
        if (newStatus != RefundInvestigationStatus.UNDER_REVIEW) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Technicians may only move an assigned investigation into review");
        if (investigation.getStatus() == RefundInvestigationStatus.OPEN) {
            investigation.setStatus(RefundInvestigationStatus.UNDER_REVIEW);
            addEvent(investigation, technician, "TECHNICIAN_STARTED_REVIEW", "Assigned technician started reviewing this refund investigation");
        }
        return toResponse(investigation);
    }

    @Transactional
    public void addAssignedTechnicianNote(String technicianEmail, Long investigationId, String note) {
        User technician = findTechnician(technicianEmail);
        RefundInvestigation investigation = investigationRepository.findByIdForUpdate(investigationId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assigned investigation not found"));
        if (!java.util.Objects.equals(investigation.getAssignedTo() == null ? null : investigation.getAssignedTo().getId(), technician.getId()))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Assigned investigation not found");
        if (investigation.getStatus() == RefundInvestigationStatus.CLOSED) throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot add notes to a closed investigation");
        if (note == null || note.isBlank() || note.trim().length() > 1000) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Note must contain 1 to 1000 characters");
        addEvent(investigation, technician, "TECHNICIAN_NOTE_ADDED", note.trim());
    }

    private User findTechnician(String email) {
        User technician = userRepository.findByEmailWithRoles(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (technician.getAccountStatus() != com.electronics.backend.enums.AccountStatus.ACTIVE
            || technician.getRoles().stream().noneMatch(role -> "TECHNICIAN".equals(role.getName())))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Active technician role is required");
        return technician;
    }

    private RefundInvestigation ensureAssigned(Long technicianId, Long investigationId) {
        return investigationRepository.findByIdAndAssignedTo_Id(investigationId, technicianId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Assigned investigation not found"));
    }

    @Transactional(readOnly = true)
    public Page<RefundInvestigationResponse> getInvestigations(
            RefundInvestigationStatus status,
            Pageable pageable
    ) {
        Page<RefundInvestigation> investigations;

        if (status == null) {
            investigations = investigationRepository
                    .findAllByOrderByCreatedAtDesc(pageable);
        } else {
            investigations = investigationRepository
                    .findAllByStatusOrderByCreatedAtDesc(status, pageable);
        }

        return investigations.map(this::toResponse);
    }
}
