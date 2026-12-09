
package com.electronics.backend.repository;

import com.electronics.backend.entity.ProductReviewCommentLike;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ProductReviewCommentLikeRepository
        extends JpaRepository<ProductReviewCommentLike, Long> {

    boolean existsByCommentIdAndUserId(
            Long commentId,
            Long userId
    );

    long countByCommentId(Long commentId);

    void deleteByCommentIdAndUserId(
            Long commentId,
            Long userId
    );

    @Query("""
        SELECT l.comment.id, COUNT(l.id)
        FROM ProductReviewCommentLike l
        WHERE l.comment.id IN :commentIds
        GROUP BY l.comment.id
        """)
    List<Object[]> countLikesByCommentIds(
            @Param("commentIds") List<Long> commentIds
    );

    @Query("""
        SELECT l.comment.id
        FROM ProductReviewCommentLike l
        WHERE l.comment.id IN :commentIds
        AND l.user.id = :userId
        """)
    List<Long> findLikedCommentIds(
            @Param("commentIds") List<Long> commentIds,
            @Param("userId") Long userId
    );
}
