package com.electronics.backend.controller;

import com.electronics.backend.dto.WishlistResponse;
import com.electronics.backend.service.WishlistService;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/wishlist")
@PreAuthorize("hasRole('CUSTOMER')")
public class WishlistController {

    private final WishlistService wishlistService;

    public WishlistController(WishlistService wishlistService) {
        this.wishlistService = wishlistService;
    }

    @PostMapping("/{productId}")
    public ResponseEntity<WishlistResponse> addToWishlist(
            @PathVariable Long productId,
            Authentication authentication
    ) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(wishlistService.addToWishlist(
                        authentication.getName(), productId
                ));
    }

    @GetMapping
    public ResponseEntity<List<WishlistResponse>> getWishlist(
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                wishlistService.getWishlist(authentication.getName())
        );
    }

    @DeleteMapping("/{productId}")
    public ResponseEntity<Map<String, String>> removeFromWishlist(
            @PathVariable Long productId,
            Authentication authentication
    ) {
        wishlistService.removeFromWishlist(
                authentication.getName(), productId
        );

        return ResponseEntity.ok(
                Map.of("message", "Product removed from wishlist")
        );
    }
}