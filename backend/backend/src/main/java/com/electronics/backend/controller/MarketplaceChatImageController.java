package com.electronics.backend.controller;

import com.electronics.backend.service.MarketplaceChatImageService;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/marketplace")
@PreAuthorize("hasRole('CUSTOMER')")
public class MarketplaceChatImageController {
    private final MarketplaceChatImageService images;

    public MarketplaceChatImageController(MarketplaceChatImageService images) { this.images = images; }

    @PostMapping(value = "/conversations/{id}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Map<String, String> upload(@AuthenticationPrincipal Jwt jwt, @PathVariable long id,
                                      @RequestPart("file") MultipartFile file) {
        return images.store(jwt.getSubject(), id, file);
    }

    @GetMapping("/chat-images/{filename:.+}")
    public ResponseEntity<org.springframework.core.io.Resource> view(@AuthenticationPrincipal Jwt jwt, @PathVariable String filename) {
        var image = images.load(jwt.getSubject(), filename);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType()))
                .header("X-Content-Type-Options", "nosniff")
                .header("Content-Disposition", "inline")
                .cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS).cachePrivate())
                .body(image.resource());
    }
}
