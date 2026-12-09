
package com.electronics.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
    name = "product_review_likes",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_review_likes_review_user",
            columnNames = {"review_id", "user_id"}
        )
    },
    indexes = {
        @Index(
            name = "idx_review_likes_user",
            columnList = "user_id,created_at"
        )
    }
)
@Getter
@Setter
@NoArgsConstructor
public class ProductReviewLike {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "review_id", nullable = false)
    private ProductReview review;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
