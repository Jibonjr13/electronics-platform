package com.electronics.backend.controller;

import com.electronics.backend.dto.*;
import com.electronics.backend.entity.MarketplaceCategory;
import com.electronics.backend.service.MarketplaceService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/marketplace")
public class MarketplaceController {
    private final MarketplaceService service;
    private final com.electronics.backend.service.MarketplaceInsightsService insights;

    public MarketplaceController(MarketplaceService service, com.electronics.backend.service.MarketplaceInsightsService insights) {
        this.service = service; this.insights = insights;
    }

    @GetMapping("/categories")
    public List<Map<String, Object>> categories() {
        return service.getCategories().stream().map(this::categoryView).toList();
    }

    @GetMapping("/feed")
    public MarketplaceFeedResponse feed(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) Long cursor,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String location,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Double latitude,
            @RequestParam(required = false) Double longitude,
            @RequestParam(required = false) Double radiusKm,
            @RequestParam(required = false) String condition,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "20") int size) {
        return service.feed(jwt == null ? null : jwt.getSubject(), cursor, category, keyword, location, minPrice, maxPrice, latitude, longitude, radiusKm, condition, sort, size);
    }

    @GetMapping("/sellers/{username}")
    public Map<String,Object> sellerProfile(@PathVariable String username) { return insights.sellerProfile(username); }

    @GetMapping("/listings/{id}")
    public MarketplaceListingResponse getListing(@PathVariable Long id) {
        return service.getListing(id);
    }

    @PostMapping("/listings")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<MarketplaceListingResponse> create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody MarketplaceListingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(jwt.getSubject(), request));
    }

    @PutMapping("/listings/{id}")
    @PreAuthorize("hasRole('CUSTOMER')")
    public MarketplaceListingResponse update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody MarketplaceListingRequest request) {
        return service.update(jwt.getSubject(), id, request);
    }

    @PatchMapping("/listings/{id}/status")
    @PreAuthorize("hasRole('CUSTOMER')")
    public MarketplaceListingResponse changeStatus(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody MarketplaceListingStatusRequest request) {
        return service.changeStatus(jwt.getSubject(), id, request.status());
    }

    @PostMapping("/listings/{id}/renew")
    @PreAuthorize("hasRole('CUSTOMER')")
    public MarketplaceListingResponse renew(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) { return service.renew(jwt.getSubject(), id); }

    @GetMapping("/listings/{id}/insights")
    @PreAuthorize("hasRole('CUSTOMER')")
    public Map<String,Object> insights(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) { return insights.insights(jwt.getSubject(), id); }

    @DeleteMapping("/listings/{id}")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) {
        service.delete(jwt.getSubject(), id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/my-listings")
    @PreAuthorize("hasRole('CUSTOMER')")
    public List<MarketplaceListingResponse> myListings(@AuthenticationPrincipal Jwt jwt) {
        return service.myListings(jwt.getSubject());
    }

    @GetMapping("/saved")
    @PreAuthorize("hasRole('CUSTOMER')")
    public List<MarketplaceListingResponse> saved(@AuthenticationPrincipal Jwt jwt) {
        return service.savedListings(jwt.getSubject());
    }

    @PostMapping("/saved/{listingId}")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<Void> save(@AuthenticationPrincipal Jwt jwt, @PathVariable Long listingId) {
        service.saveListing(jwt.getSubject(), listingId);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    @DeleteMapping("/saved/{listingId}")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<Void> unsave(@AuthenticationPrincipal Jwt jwt, @PathVariable Long listingId) {
        service.unsaveListing(jwt.getSubject(), listingId);
        return ResponseEntity.noContent().build();
    }

    private Map<String, Object> categoryView(MarketplaceCategory category) {
        return Map.of("id", category.getId(), "name", category.getName(),
                "slug", category.getSlug(), "icon", category.getIcon() == null ? "package" : category.getIcon());
    }
}
