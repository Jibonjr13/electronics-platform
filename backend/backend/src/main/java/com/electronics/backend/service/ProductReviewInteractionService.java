
package com.electronics.backend.service;

import com.electronics.backend.dto.ProductReviewCommentRequest;
import com.electronics.backend.dto.ProductReviewCommentResponse;
import com.electronics.backend.dto.ProductReviewCommentUpdateRequest;
import com.electronics.backend.dto.ProductReviewLikeResponse;
import com.electronics.backend.entity.Product;
import com.electronics.backend.entity.ProductReview;
import com.electronics.backend.entity.ProductReviewComment;
import com.electronics.backend.entity.ProductReviewCommentLike;
import com.electronics.backend.entity.ProductReviewLike;
import com.electronics.backend.entity.User;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.enums.ProductReviewStatus;
import com.electronics.backend.repository.ProductReviewCommentLikeRepository;
import com.electronics.backend.repository.ProductReviewCommentRepository;
import com.electronics.backend.repository.ProductReviewLikeRepository;
import com.electronics.backend.repository.ProductReviewRepository;
import com.electronics.backend.repository.UserRepository;

import jakarta.persistence.EntityManager;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class ProductReviewInteractionService {

    private final ProductReviewRepository reviewRepository;
    private final ProductReviewCommentRepository commentRepository;
    private final ProductReviewLikeRepository reviewLikeRepository;
    private final ProductReviewCommentLikeRepository commentLikeRepository;
    private final UserRepository userRepository;
    private final EntityManager entityManager;
    private final AppNotificationService appNotificationService;

    public ProductReviewInteractionService(
            ProductReviewRepository reviewRepository,
            ProductReviewCommentRepository commentRepository,
            ProductReviewLikeRepository reviewLikeRepository,
            ProductReviewCommentLikeRepository commentLikeRepository,
            UserRepository userRepository,
            EntityManager entityManager,
            AppNotificationService appNotificationService
    ) {
        this.reviewRepository = reviewRepository;
        this.commentRepository = commentRepository;
        this.reviewLikeRepository = reviewLikeRepository;
        this.commentLikeRepository = commentLikeRepository;
        this.userRepository = userRepository;
        this.entityManager = entityManager;
        this.appNotificationService = appNotificationService;
    }

    // =========================================================
    // PRODUCT DISCUSSION
    // Public reading; authentication is required for mutations.
    // =========================================================

    @Transactional(readOnly = true)
    public List<ProductReviewCommentResponse> getComments(
            Long productId,
            String email
    ) {
        getProductOrThrow(productId);

        List<ProductReviewComment> comments =
                commentRepository.findAllWithUsersByProductId(productId);

        if (comments.isEmpty()) {
            return List.of();
        }

        List<Long> commentIds = comments.stream()
                .map(ProductReviewComment::getId)
                .toList();

        Map<Long, Long> likeCounts = new HashMap<>();

        for (Object[] row :
                commentLikeRepository.countLikesByCommentIds(commentIds)) {
            likeCounts.put(
                    ((Number) row[0]).longValue(),
                    ((Number) row[1]).longValue()
            );
        }

        Set<Long> likedCommentIds = new HashSet<>();

        if (email != null && !email.isBlank()) {
            User currentUser = findActiveUser(email);

            likedCommentIds.addAll(
                    commentLikeRepository.findLikedCommentIds(
                            commentIds,
                            currentUser.getId()
                    )
            );
        }

        return buildCommentTree(
                productId,
                comments,
                likeCounts,
                likedCommentIds
        );
    }

    // =========================================================
    // CREATE DISCUSSION COMMENT / NESTED REPLY
    // =========================================================

    @Transactional
    public ProductReviewCommentResponse createComment(
            Long productId,
            ProductReviewCommentRequest request,
            String email
    ) {
        Product product = getProductOrThrow(productId);
        User user = findActiveUser(email);

        ProductReviewComment parent = null;

        if (request.parentCommentId() != null) {
            parent = commentRepository
                    .findByIdForUpdate(request.parentCommentId())
                    .orElseThrow(() -> new ResponseStatusException(
                            HttpStatus.NOT_FOUND,
                            "Parent comment not found"
                    ));

            if (!parent.getProduct().getId().equals(productId)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "Parent comment belongs to another product"
                );
            }
        }

        ProductReviewComment comment = new ProductReviewComment();
        comment.setProduct(product);
        comment.setUser(user);
        comment.setParentComment(parent);
        comment.setContent(request.content().trim());

        ProductReviewComment saved = commentRepository.save(comment);
        ProductReviewComment root = parent;
        while (root != null && root.getParentComment() != null) root = root.getParentComment();
        appNotificationService.discussionComment(user,
                root == null ? null : root.getUser().getId(), saved.getId(), productId, parent != null);

        return toCommentResponse(
                saved,
                0,
                false,
                List.of()
        );
    }

    // =========================================================
    // EDIT OWN DISCUSSION COMMENT
    // =========================================================

    @Transactional
    public ProductReviewCommentResponse updateComment(
            Long commentId,
            ProductReviewCommentUpdateRequest request,
            String email
    ) {
        User user = findActiveUser(email);

        ProductReviewComment comment =
                commentRepository.findByIdForUpdate(commentId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Comment not found"
                        ));

        if (!comment.getUser().getId().equals(user.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You can only edit your own comment"
            );
        }

        comment.setContent(request.content().trim());
        comment.setEditedAt(LocalDateTime.now());

        return toCommentResponse(
                comment,
                commentLikeRepository.countByCommentId(commentId),
                commentLikeRepository.existsByCommentIdAndUserId(
                        commentId,
                        user.getId()
                ),
                List.of()
        );
    }

    // =========================================================
    // DELETE OWN COMMENT OR ADMIN DELETE
    // Database ON DELETE CASCADE removes descendants and likes.
    // =========================================================

    @Transactional
    public void deleteComment(
            Long commentId,
            String email
    ) {
        User user = findActiveUser(email);

        ProductReviewComment comment =
                commentRepository.findByIdForUpdate(commentId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Comment not found"
                        ));

        boolean owner = comment.getUser().getId().equals(user.getId());

        boolean admin = user.getRoles().stream()
                .anyMatch(role -> "ADMIN".equals(role.getName()));

        if (!owner && !admin) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not allowed to delete this comment"
            );
        }

        int deletedRows =
                commentRepository.deleteCommentDirectly(commentId);

        if (deletedRows != 1) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Comment not found"
            );
        }
    }

    // =========================================================
    // LIKE / UNLIKE PRODUCT REVIEW
    // Review likes remain independent of product discussion.
    // =========================================================

    @Transactional
    public ProductReviewLikeResponse likeReview(
            Long reviewId,
            String email
    ) {
        User user = findActiveUser(email);
        ProductReview review = getApprovedReviewForUpdate(reviewId);

        if (!reviewLikeRepository.existsByReviewIdAndUserId(
                reviewId,
                user.getId()
        )) {
            ProductReviewLike like = new ProductReviewLike();
            like.setReview(review);
            like.setUser(user);
            reviewLikeRepository.save(like);
        }

        return new ProductReviewLikeResponse(
                reviewId,
                reviewLikeRepository.countByReviewId(reviewId),
                true
        );
    }

    @Transactional
    public ProductReviewLikeResponse unlikeReview(
            Long reviewId,
            String email
    ) {
        User user = findActiveUser(email);

        getApprovedReviewForUpdate(reviewId);

        reviewLikeRepository.deleteByReviewIdAndUserId(
                reviewId,
                user.getId()
        );

        return new ProductReviewLikeResponse(
                reviewId,
                reviewLikeRepository.countByReviewId(reviewId),
                false
        );
    }

    // =========================================================
    // LIKE / UNLIKE DISCUSSION COMMENT
    // =========================================================

    @Transactional
    public ProductReviewLikeResponse likeComment(
            Long commentId,
            String email
    ) {
        User user = findActiveUser(email);

        ProductReviewComment comment =
                commentRepository.findByIdForUpdate(commentId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Comment not found"
                        ));

        if (!commentLikeRepository.existsByCommentIdAndUserId(
                commentId,
                user.getId()
        )) {
            ProductReviewCommentLike like =
                    new ProductReviewCommentLike();

            like.setComment(comment);
            like.setUser(user);

            commentLikeRepository.save(like);
        }

        return new ProductReviewLikeResponse(
                commentId,
                commentLikeRepository.countByCommentId(commentId),
                true
        );
    }

    @Transactional
    public ProductReviewLikeResponse unlikeComment(
            Long commentId,
            String email
    ) {
        User user = findActiveUser(email);

        commentRepository.findByIdForUpdate(commentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Comment not found"
                ));

        commentLikeRepository.deleteByCommentIdAndUserId(
                commentId,
                user.getId()
        );

        return new ProductReviewLikeResponse(
                commentId,
                commentLikeRepository.countByCommentId(commentId),
                false
        );
    }

    // =========================================================
    // PRODUCT HELPER
    // =========================================================

    private Product getProductOrThrow(Long productId) {
        Product product = entityManager.find(Product.class, productId);

        if (product == null) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Product not found"
            );
        }

        return product;
    }

    // =========================================================
    // REVIEW HELPERS
    // =========================================================

    private ProductReview getApprovedReviewForUpdate(Long reviewId) {
        ProductReview review = reviewRepository.findByIdForUpdate(reviewId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Review not found"
                ));

        ensureApprovedReview(review);
        return review;
    }

    private void ensureApprovedReview(ProductReview review) {
        if (review.getStatus() != ProductReviewStatus.APPROVED) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Review not found"
            );
        }
    }

    // =========================================================
    // USER HELPER
    // =========================================================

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

    // =========================================================
    // BUILD NESTED DISCUSSION TREE
    // Iterative conversion supports deep nesting.
    // =========================================================

    private List<ProductReviewCommentResponse> buildCommentTree(
            Long productId,
            List<ProductReviewComment> comments,
            Map<Long, Long> likeCounts,
            Set<Long> likedCommentIds
    ) {
        Map<Long, CommentNode> nodes = new HashMap<>();
        List<CommentNode> roots = new ArrayList<>();

        for (ProductReviewComment comment : comments) {
            nodes.put(
                    comment.getId(),
                    new CommentNode(comment)
            );
        }

        for (ProductReviewComment comment : comments) {
            CommentNode node = nodes.get(comment.getId());

            if (comment.getParentComment() == null) {
                roots.add(node);
            } else {
                CommentNode parent =
                        nodes.get(comment.getParentComment().getId());

                if (parent != null) {
                    parent.children.add(node);
                } else {
                    roots.add(node);
                }
            }
        }

        Deque<NodeFrame> stack = new ArrayDeque<>();

        for (int i = roots.size() - 1; i >= 0; i--) {
            stack.push(new NodeFrame(roots.get(i), false));
        }

        Map<Long, ProductReviewCommentResponse> responses =
                new HashMap<>();

        while (!stack.isEmpty()) {
            NodeFrame frame = stack.pop();
            CommentNode node = frame.node();

            if (!frame.visited()) {
                stack.push(new NodeFrame(node, true));

                for (int i = node.children.size() - 1; i >= 0; i--) {
                    stack.push(
                            new NodeFrame(node.children.get(i), false)
                    );
                }
            } else {
                List<ProductReviewCommentResponse> replies =
                        new ArrayList<>();

                for (CommentNode child : node.children) {
                    ProductReviewCommentResponse childResponse =
                            responses.get(child.comment.getId());

                    if (childResponse != null) {
                        replies.add(childResponse);
                    }
                }

                ProductReviewComment comment = node.comment;

                ProductReviewCommentResponse response =
                        toCommentResponse(
                                comment,
                                likeCounts.getOrDefault(
                                        comment.getId(),
                                        0L
                                ),
                                likedCommentIds.contains(comment.getId()),
                                replies
                        );

                responses.put(comment.getId(), response);
            }
        }

        List<ProductReviewCommentResponse> result = new ArrayList<>();

        for (CommentNode root : roots) {
            ProductReviewCommentResponse response =
                    responses.get(root.comment.getId());

            if (response != null) {
                result.add(response);
            }
        }

        return result;
    }

    private ProductReviewCommentResponse toCommentResponse(
            ProductReviewComment comment,
            long likeCount,
            boolean likedByCurrentUser,
            List<ProductReviewCommentResponse> replies
    ) {
        return new ProductReviewCommentResponse(
                comment.getId(),
                comment.getProduct().getId(),
                comment.getParentComment() != null
                        ? comment.getParentComment().getId()
                        : null,
                comment.getUser().getId(),
                comment.getUser().getUsername(),
                comment.getUser().getName(),
                comment.getUser().getAvatarUrl(),
                comment.getContent(),
                comment.getCreatedAt(),
                comment.getEditedAt(),
                likeCount,
                likedByCurrentUser,
                replies
        );
    }

    private static class CommentNode {
        private final ProductReviewComment comment;
        private final List<CommentNode> children = new ArrayList<>();

        private CommentNode(ProductReviewComment comment) {
            this.comment = comment;
        }
    }

    private record NodeFrame(
            CommentNode node,
            boolean visited
    ) {}
}
