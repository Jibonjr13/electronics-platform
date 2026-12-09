package com.electronics.backend.controller;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import static com.electronics.backend.dto.ChatbotDtos.*;
import com.electronics.backend.service.ShoppingChatbotService;

@RestController
@RequestMapping("/api/chatbot")
@RequiredArgsConstructor
public class ShoppingChatbotController {

    private final ShoppingChatbotService service;

    @PostMapping
    public ChatResponse chat(
            @RequestBody ChatRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return service.chat(
                request,
                jwt == null ? null : jwt.getSubject()
        );
    }
}