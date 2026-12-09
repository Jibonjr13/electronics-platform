
package com.electronics.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "product_review_comments",
    indexes = {
        @Index(
            name = "idx_discussion_comments_timeline",
            columnList = "product_id,parent_comment_id,created_at,id"
        ),
        @Index(
            name = "idx_review_comments_user",
            columnList = "user_id,created_at"
        ),
        @Index(
            name = "idx_review_comments_parent",
            columnList = "parent_comment_id"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class ProductReviewComment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "parent_comment_id")
    private ProductReviewComment parentComment;

    @Column(nullable = false, length = 2000)
    private String content;

    @Column(name = "edited_at")
    private LocalDateTime editedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
