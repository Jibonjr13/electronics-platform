
package com.electronics.backend.repository;

import com.electronics.backend.entity.ProductReviewComment;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductReviewCommentRepository
        extends JpaRepository<ProductReviewComment, Long> {

    @Query("""
        SELECT c
        FROM ProductReviewComment c
        JOIN FETCH c.user
        WHERE c.product.id = :productId
        ORDER BY c.createdAt ASC, c.id ASC
        """)
    List<ProductReviewComment> findAllWithUsersByProductId(
            @Param("productId") Long productId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT c
        FROM ProductReviewComment c
        WHERE c.id = :id
        """)
    Optional<ProductReviewComment> findByIdForUpdate(
            @Param("id") Long id
    );

    @Query("""
        SELECT c.product.id
        FROM ProductReviewComment c
        WHERE c.id = :commentId
        """)
    Optional<Long> findProductIdByCommentId(
            @Param("commentId") Long commentId
    );

    @Modifying(
        flushAutomatically = true,
        clearAutomatically = true
    )
    @Query(
        value = """
            DELETE FROM product_review_comments
            WHERE id = :commentId
            """,
        nativeQuery = true
    )
    int deleteCommentDirectly(
            @Param("commentId") Long commentId
    );
}
