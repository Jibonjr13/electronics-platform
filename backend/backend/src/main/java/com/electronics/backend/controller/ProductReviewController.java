
package com.electronics.backend.controller;

import com.electronics.backend.dto.ProductRatingSummaryResponse;
import com.electronics.backend.dto.ProductReviewRequest;
import com.electronics.backend.dto.ProductReviewResponse;
import com.electronics.backend.dto.ProductReviewSubmissionResult;
import com.electronics.backend.service.ProductReviewService;

import jakarta.validation.Valid;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ProductReviewController {

    private final ProductReviewService reviewService;

    public ProductReviewController(ProductReviewService reviewService) {
        this.reviewService = reviewService;
    }

    /**
     * Public product reviews.
     * Authentication is optional.
     */
    @GetMapping("/products/{productId}/reviews")
    public Page<ProductReviewResponse> getProductReviews(
            @PathVariable Long productId,
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return reviewService.getPublicReviews(
                productId,
                createPageable(page, size),
                jwt != null ? jwt.getSubject() : null
        );
    }

    /**
     * Public product rating summary.
     */
    @GetMapping("/products/{productId}/reviews/summary")
    public ProductRatingSummaryResponse getRatingSummary(
            @PathVariable Long productId
    ) {
        return reviewService.getRatingSummary(productId);
    }

    /**
     * Create or update the authenticated customer's review.
     *
     * New review: 201 CREATED
     * Existing review update: 200 OK
     */
    @PostMapping("/products/{productId}/reviews")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ProductReviewResponse> submitReview(
            @PathVariable Long productId,
            @Valid @RequestBody ProductReviewRequest request,
            @AuthenticationPrincipal Jwt jwt
    ) {
        ProductReviewSubmissionResult result =
                reviewService.submitReview(
                        productId,
                        request,
                        jwt.getSubject()
                );

        HttpStatus status = result.created()
                ? HttpStatus.CREATED
                : HttpStatus.OK;

        return ResponseEntity
                .status(status)
                .body(result.review());
    }

    /**
     * Get the authenticated customer's reviews.
     */
    @GetMapping("/users/me/reviews")
    @PreAuthorize("hasRole('CUSTOMER')")
    public Page<ProductReviewResponse> getMyReviews(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        return reviewService.getMyReviews(
                jwt.getSubject(),
                createPageable(page, size)
        );
    }

    /**
     * Admin soft-removes a review.
     */
    @DeleteMapping("/admin/product-reviews/{reviewId}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deleteReview(
            @PathVariable Long reviewId,
            @RequestParam(required = false) String reason,
            @AuthenticationPrincipal Jwt jwt
    ) {
        reviewService.deleteReview(
                reviewId,
                jwt.getSubject(),
                reason
        );

        return ResponseEntity.noContent().build();
    }

    /**
     * Safely creates pagination parameters.
     */
    private Pageable createPageable(int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.max(1, Math.min(size, 50));

        return PageRequest.of(
                safePage,
                safeSize,
                Sort.by(Sort.Direction.DESC, "createdAt")
        );
    }
}
