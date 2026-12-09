package com.electronics.backend.controller;

import com.electronics.backend.entity.AccountDeletionRequest;
import com.electronics.backend.repository.AccountDeletionRequestRepository;
import com.electronics.backend.service.AccountManagementService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/api/admin/account-deletion-requests")
@PreAuthorize("hasRole('ADMIN')")
public class AdminAccountDeletionController {
    private final AccountDeletionRequestRepository requests;
    private final AccountManagementService service;
    public AdminAccountDeletionController(AccountDeletionRequestRepository requests, AccountManagementService service) { this.requests = requests; this.service = service; }
    public record DeletionRequestView(Long id, Long userId, String name, String email, String status, LocalDateTime requestedAt) {
        static DeletionRequestView from(AccountDeletionRequest r) {
            return new DeletionRequestView(r.getId(), r.getUser().getId(), r.getUser().getName(), r.getUser().getEmail(), r.getStatus(), r.getRequestedAt());
        }
    }
    @GetMapping public List<DeletionRequestView> pending() { return requests.findAllWithUserByStatus("PENDING").stream().map(DeletionRequestView::from).toList(); }
    @PostMapping("/{id}/complete") public ResponseEntity<Void> complete(@PathVariable Long id) { service.completeDeletionRequest(id); return ResponseEntity.noContent().build(); }
    @PostMapping("/{id}/reject") public ResponseEntity<Void> reject(@PathVariable Long id) { service.rejectDeletionRequest(id); return ResponseEntity.noContent().build(); }
}
