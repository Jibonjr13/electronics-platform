
package com.electronics.backend.service;

import com.electronics.backend.dto.ProductRatingSummaryResponse;
import com.electronics.backend.dto.ProductReviewRequest;
import com.electronics.backend.dto.ProductReviewResponse;
import com.electronics.backend.dto.ProductReviewSubmissionResult;
import com.electronics.backend.entity.Order;
import com.electronics.backend.entity.OrderItem;
import com.electronics.backend.entity.ProductReview;
import com.electronics.backend.entity.User;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.enums.OrderStatus;
import com.electronics.backend.enums.ProductReviewStatus;
import com.electronics.backend.repository.OrderItemRepository;
import com.electronics.backend.repository.ProductRepository;
import com.electronics.backend.repository.ProductReviewLikeRepository;
import com.electronics.backend.repository.ProductReviewRepository;
import com.electronics.backend.repository.UserRepository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
public class ProductReviewService {

    private final ProductReviewRepository reviewRepository;
    private final OrderItemRepository orderItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final ProductReviewLikeRepository reviewLikeRepository;
    private final AppNotificationService appNotificationService;

    public ProductReviewService(
            ProductReviewRepository reviewRepository,
            OrderItemRepository orderItemRepository,
            ProductRepository productRepository,
            UserRepository userRepository,
            ProductReviewLikeRepository reviewLikeRepository,
            AppNotificationService appNotificationService
    ) {
        this.reviewRepository = reviewRepository;
        this.orderItemRepository = orderItemRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.reviewLikeRepository = reviewLikeRepository;
        this.appNotificationService = appNotificationService;
    }

    /**
     * Creates the first review for a customer/product pair.
     * Subsequent submissions update the existing review.
     *
     * A customer must own the supplied delivered order item.
     * The original order item reference is retained when updating.
     */
    @Transactional
    public ProductReviewSubmissionResult submitReview(
            Long productId,
            ProductReviewRequest request,
            String email
    ) {
        /*
         * Lock the customer row first.
         * This serializes concurrent review submissions
         * by the same customer.
         */
        User customer = userRepository.findByEmailForUpdate(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Customer not found"
                ));

        if (customer.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Your account is not active"
            );
        }

        if (!productRepository.existsById(productId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Product not found"
            );
        }

        String title = normalize(request.title());
        String comment = normalize(request.comment());

        if (title == null && comment == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Please provide a review title or comment"
            );
        }

        /*
         * Validate delivered purchase ownership and product.
         */
        OrderItem submittedOrderItem =
                orderItemRepository.findById(request.orderItemId())
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Order item not found"
                        ));

        Order order = submittedOrderItem.getOrder();

        if (order == null
                || order.getUser() == null
                || !Objects.equals(
                        order.getUser().getId(),
                        customer.getId()
                )) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You can only review your own purchased products"
            );
        }

        if (order.getStatus() != OrderStatus.DELIVERED) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "You can review a product only after delivery"
            );
        }

        if (submittedOrderItem.getProduct() == null
                || !Objects.equals(
                        submittedOrderItem.getProduct().getId(),
                        productId
                )) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This order item does not belong to the requested product"
            );
        }

        /*
         * Find and lock existing review for this customer/product.
         * V17 unique constraint is the final database safeguard.
         */
        ProductReview existingReview =
                reviewRepository.findByUserIdAndProductIdForUpdate(
                        customer.getId(),
                        productId
                ).orElse(null);

        if (existingReview != null) {

            if (existingReview.getStatus()
                    == ProductReviewStatus.REJECTED) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "This review has been removed and cannot be edited"
                );
            }

            /*
             * Update existing review.
             * Preserve original purchase reference, likes,
             * comments and moderation information.
             */
            existingReview.setRating(request.rating());
            existingReview.setTitle(title);
            existingReview.setComment(comment);

            ProductReview savedReview =
                    reviewRepository.save(existingReview);

            return new ProductReviewSubmissionResult(
                    buildSubmissionResponse(savedReview, customer),
                    false
            );
        }

        /*
         * Prevent an order item from being associated
         * with more than one review.
         */
        if (reviewRepository.existsByOrderItemId(
                submittedOrderItem.getId()
        )) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This purchased item has already been used for a review"
            );
        }

        ProductReview review = new ProductReview();

        review.setProduct(submittedOrderItem.getProduct());
        review.setUser(customer);
        review.setOrderItem(submittedOrderItem);
        review.setRating(request.rating());
        review.setTitle(title);
        review.setComment(comment);

        // New reviews are publicly visible immediately.
        review.setStatus(ProductReviewStatus.APPROVED);

        ProductReview savedReview = reviewRepository.save(review);

        return new ProductReviewSubmissionResult(
                buildSubmissionResponse(savedReview, customer),
                true
        );
    }

    private ProductReviewResponse buildSubmissionResponse(
            ProductReview review,
            User customer
    ) {
        List<Long> reviewIds = List.of(review.getId());

        long likeCount = 0L;

        for (Object[] row :
                reviewLikeRepository.countLikesByReviewIds(reviewIds)) {

            if (Objects.equals(
                    ((Number) row[0]).longValue(),
                    review.getId()
            )) {
                likeCount = ((Number) row[1]).longValue();
                break;
            }
        }

        boolean likedByCurrentUser =
                reviewLikeRepository.findLikedReviewIds(
                        reviewIds,
                        customer.getId()
                ).contains(review.getId());

        return toResponse(
                review,
                likeCount,
                likedByCurrentUser
        );
    }

    @Transactional(readOnly = true)
    public Page<ProductReviewResponse> getPublicReviews(
            Long productId,
            Pageable pageable,
            String email
    ) {
        if (!productRepository.existsById(productId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Product not found"
            );
        }

        Page<ProductReview> reviews =
                reviewRepository.findAllByProductIdAndStatusOrderByCreatedAtDesc(
                        productId,
                        ProductReviewStatus.APPROVED,
                        pageable
                );

        return mapReviewPage(reviews, email);
    }

    @Transactional(readOnly = true)
    public ProductRatingSummaryResponse getRatingSummary(
            Long productId
    ) {
        if (!productRepository.existsById(productId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Product not found"
            );
        }

        List<Object[]> results = reviewRepository.getRatingSummary(
                productId,
                ProductReviewStatus.APPROVED
        );

        long totalReviews = 0L;
        BigDecimal averageRating = BigDecimal.ZERO;

        if (!results.isEmpty()) {
            Object[] result = results.get(0);

            if (result[0] instanceof Number count) {
                totalReviews = count.longValue();
            }

            if (result[1] != null) {
                averageRating = new BigDecimal(
                        result[1].toString()
                );
            }
        }

        averageRating = averageRating.setScale(
                2,
                RoundingMode.HALF_UP
        );

        return new ProductRatingSummaryResponse(
                totalReviews,
                averageRating
        );
    }

    @Transactional(readOnly = true)
    public Page<ProductReviewResponse> getMyReviews(
            String email,
            Pageable pageable
    ) {
        User customer = findActiveUser(email);

        Page<ProductReview> reviews =
                reviewRepository.findAllByUserIdOrderByCreatedAtDesc(
                        customer.getId(),
                        pageable
                );

        return mapReviewPage(reviews, email);
    }

    @Transactional
    public void deleteReview(
            Long reviewId,
            String adminEmail,
            String reason
    ) {
        User admin = userRepository.findByEmail(adminEmail)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Admin not found"
                ));

        if (admin.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Your account is not active"
            );
        }

        ProductReview review = reviewRepository.findByIdForUpdate(reviewId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Review not found"
                ));

        if (review.getStatus() == ProductReviewStatus.REJECTED) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Review has already been removed"
            );
        }

        String moderationReason = normalize(reason);

        if (moderationReason != null
                && moderationReason.length() > 500) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Deletion reason cannot exceed 500 characters"
            );
        }

        review.setStatus(ProductReviewStatus.REJECTED);
        review.setModeratedBy(admin);
        review.setModeratedAt(LocalDateTime.now());
        review.setModerationReason(
                moderationReason != null
                        ? moderationReason
                        : "Removed by administrator"
        );
        appNotificationService.create(review.getUser().getId(), admin.getId(), "REVIEW_MODERATED",
                "Your product review was removed", "Your review for " + review.getProduct().getName() + " was removed by moderation.",
                "/products/" + review.getProduct().getId(), "review-moderated:" + review.getId());
    }

    private Page<ProductReviewResponse> mapReviewPage(
            Page<ProductReview> reviews,
            String email
    ) {
        if (reviews.isEmpty()) {
            return reviews.map(review -> toResponse(
                    review,
                    0L,
                    false
            ));
        }

        List<Long> reviewIds = reviews.getContent()
                .stream()
                .map(ProductReview::getId)
                .toList();

        Map<Long, Long> likeCounts = new HashMap<>();

        for (Object[] row :
                reviewLikeRepository.countLikesByReviewIds(reviewIds)) {
            likeCounts.put(
                    ((Number) row[0]).longValue(),
                    ((Number) row[1]).longValue()
            );
        }

        Set<Long> likedReviewIds = new HashSet<>();

        if (email != null && !email.isBlank()) {
            User currentUser = findActiveUser(email);

            likedReviewIds.addAll(
                    reviewLikeRepository.findLikedReviewIds(
                            reviewIds,
                            currentUser.getId()
                    )
            );
        }

        return reviews.map(review -> toResponse(
                review,
                likeCounts.getOrDefault(review.getId(), 0L),
                likedReviewIds.contains(review.getId())
        ));
    }

    private User findActiveUser(String email) {
        User user = userRepository.findByEmailWithRoles(email)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Authenticated user not found"
                ));

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Your account is not active"
            );
        }

        return user;
    }

    private ProductReviewResponse toResponse(
            ProductReview review,
            long likeCount,
            boolean likedByCurrentUser
    ) {
        boolean verifiedPurchase =
                review.getOrderItem() != null
                && review.getOrderItem().getOrder() != null
                && review.getOrderItem().getOrder().getStatus()
                        == OrderStatus.DELIVERED;

        return new ProductReviewResponse(
                review.getId(),
                review.getProduct().getId(),
                review.getOrderItem() != null
                        ? review.getOrderItem().getId()
                        : null,
                review.getUser().getName(),
                review.getRating(),
                review.getTitle(),
                review.getComment(),
                verifiedPurchase,
                review.getCreatedAt(),
                likeCount,
                likedByCurrentUser,
                review.getStatus()
        );
    }

    private String normalize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }

        return value.trim();
    }
}
