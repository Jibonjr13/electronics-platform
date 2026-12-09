package com.electronics.backend.controller;

import com.electronics.backend.dto.CartItemRequest;
import com.electronics.backend.dto.CartQuantityUpdateRequest;
import com.electronics.backend.dto.CartResponse;
import com.electronics.backend.service.CartService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/cart")
@PreAuthorize("hasRole('CUSTOMER')")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @PostMapping("/items")
    public ResponseEntity<CartResponse> addToCart(
            @Valid @RequestBody CartItemRequest request,
            Authentication authentication
    ) {
        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(cartService.addToCart(
                        authentication.getName(), request
                ));
    }

    @GetMapping
    public ResponseEntity<CartResponse> getCart(
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                cartService.getCart(authentication.getName())
        );
    }

    @PatchMapping("/items/{productId}")
    public ResponseEntity<CartResponse> updateQuantity(
            @PathVariable Long productId,
            @Valid @RequestBody CartQuantityUpdateRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                cartService.updateQuantity(
                        authentication.getName(),
                        productId,
                        request
                )
        );
    }

    @DeleteMapping("/items/{productId}")
    public ResponseEntity<Map<String, String>> removeFromCart(
            @PathVariable Long productId,
            Authentication authentication
    ) {
        cartService.removeFromCart(
                authentication.getName(), productId
        );

        return ResponseEntity.ok(
                Map.of("message", "Product removed from cart")
        );
    }

    @DeleteMapping("/items")
    public ResponseEntity<Map<String, String>> clearCart(
            Authentication authentication
    ) {
        cartService.clearCart(authentication.getName());

        return ResponseEntity.ok(
                Map.of("message", "Cart cleared successfully")
        );
    }
}