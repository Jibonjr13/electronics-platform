
package com.electronics.backend.repository;

import com.electronics.backend.entity.ProductReviewLike;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProductReviewLikeRepository
        extends JpaRepository<ProductReviewLike, Long> {

    boolean existsByReviewIdAndUserId(
            Long reviewId,
            Long userId
    );

    long countByReviewId(Long reviewId);

    void deleteByReviewIdAndUserId(
            Long reviewId,
            Long userId
    );

    @Query("""
        SELECT l.review.id, COUNT(l.id)
        FROM ProductReviewLike l
        WHERE l.review.id IN :reviewIds
        GROUP BY l.review.id
        """)
    List<Object[]> countLikesByReviewIds(
            @Param("reviewIds") List<Long> reviewIds
    );

    @Query("""
        SELECT l.review.id
        FROM ProductReviewLike l
        WHERE l.review.id IN :reviewIds
        AND l.user.id = :userId
        """)
    List<Long> findLikedReviewIds(
            @Param("reviewIds") List<Long> reviewIds,
            @Param("userId") Long userId
    );
}
