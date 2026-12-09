
package com.electronics.backend.controller;

import com.electronics.backend.dto.ProductReviewCommentRequest;
import com.electronics.backend.dto.ProductReviewCommentResponse;
import com.electronics.backend.dto.ProductReviewCommentUpdateRequest;
import com.electronics.backend.dto.ProductReviewLikeResponse;
import com.electronics.backend.service.ProductReviewInteractionService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class ProductReviewInteractionController {

    private final ProductReviewInteractionService interactionService;

    public ProductReviewInteractionController(
            ProductReviewInteractionService interactionService
    ) {
        this.interactionService = interactionService;
    }

    // =========================================================
    // PRODUCT DISCUSSION - PUBLIC READ
    // =========================================================

    @GetMapping("/api/products/{productId}/discussion")
    public ResponseEntity<List<ProductReviewCommentResponse>> getDiscussion(
            @PathVariable Long productId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        String email = jwt != null ? jwt.getSubject() : null;

        return ResponseEntity.ok(
                interactionService.getComments(productId, email)
        );
    }

    // =========================================================
    // PRODUCT DISCUSSION - CREATE COMMENT / REPLY
    // =========================================================

    @PostMapping("/api/products/{productId}/discussion")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ProductReviewCommentResponse> createComment(
            @PathVariable Long productId,
            @Valid @RequestBody ProductReviewCommentRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        ProductReviewCommentResponse response =
                interactionService.createComment(
                        productId,
                        request,
                        jwt.getSubject()
                );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    // =========================================================
    // PRODUCT DISCUSSION - UPDATE OWN COMMENT
    // =========================================================

    @PatchMapping("/api/product-discussion-comments/{commentId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ProductReviewCommentResponse> updateComment(
            @PathVariable Long commentId,
            @Valid @RequestBody ProductReviewCommentUpdateRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return ResponseEntity.ok(
                interactionService.updateComment(
                        commentId,
                        request,
                        jwt.getSubject()
                )
        );
    }

    // =========================================================
    // PRODUCT DISCUSSION - DELETE COMMENT
    // Owner or ADMIN
    // =========================================================

    @DeleteMapping("/api/product-discussion-comments/{commentId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> deleteComment(
            @PathVariable Long commentId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        interactionService.deleteComment(
                commentId,
                jwt.getSubject()
        );

        return ResponseEntity.noContent().build();
    }

    // =========================================================
    // PRODUCT DISCUSSION - LIKE / UNLIKE COMMENT
    // =========================================================

    @PutMapping("/api/product-discussion-comments/{commentId}/like")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ProductReviewLikeResponse> likeComment(
            @PathVariable Long commentId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return ResponseEntity.ok(
                interactionService.likeComment(
                        commentId,
                        jwt.getSubject()
                )
        );
    }

    @DeleteMapping("/api/product-discussion-comments/{commentId}/like")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ProductReviewLikeResponse> unlikeComment(
            @PathVariable Long commentId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return ResponseEntity.ok(
                interactionService.unlikeComment(
                        commentId,
                        jwt.getSubject()
                )
        );
    }

    // =========================================================
    // PRODUCT REVIEWS - LIKE / UNLIKE
    // =========================================================

    @PutMapping("/api/product-reviews/{reviewId}/like")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ProductReviewLikeResponse> likeReview(
            @PathVariable Long reviewId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return ResponseEntity.ok(
                interactionService.likeReview(
                        reviewId,
                        jwt.getSubject()
                )
        );
    }

    @DeleteMapping("/api/product-reviews/{reviewId}/like")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ProductReviewLikeResponse> unlikeReview(
            @PathVariable Long reviewId,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return ResponseEntity.ok(
                interactionService.unlikeReview(
                        reviewId,
                        jwt.getSubject()
                )
        );
    }
}
