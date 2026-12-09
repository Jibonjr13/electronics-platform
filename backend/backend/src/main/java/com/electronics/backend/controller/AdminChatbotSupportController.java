package com.electronics.backend.controller;

import com.electronics.backend.entity.ChatbotSupportTicket;
import com.electronics.backend.repository.ChatbotSupportTicketRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

import static com.electronics.backend.dto.ChatbotDtos.*;

@RestController
@RequestMapping("/api/admin/chatbot/support-tickets")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminChatbotSupportController {

    private final ChatbotSupportTicketRepository repo;

    @GetMapping
    public List<TicketResponse> list() {
        return repo.findAllWithCustomerByOrderByCreatedAtDesc()
                .stream()
                .map(this::dto)
                .toList();
    }

    @Transactional
    @PatchMapping("/{id}/status")
    public TicketResponse status(
            @PathVariable Long id,
            @RequestBody Map<String, String> body
    ) {
        ChatbotSupportTicket t = repo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Support ticket not found"
                ));

        String s = body == null ? null : body.get("status");

        if (!Set.of("OPEN", "IN_PROGRESS", "RESOLVED", "CLOSED").contains(s)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid ticket status"
            );
        }

        t.setStatus(s);

        return dto(repo.save(t));
    }

    private TicketResponse dto(ChatbotSupportTicket t) {
        return new TicketResponse(
                t.getId(),
                t.getStatus(),
                t.getSubject(),
                t.getMessage(),
                t.getCustomer().getName(),
                t.getCustomer().getEmail(),
                t.getCreatedAt()
        );
    }
}