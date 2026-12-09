
package com.electronics.backend.repository;

import com.electronics.backend.entity.ProductReview;
import com.electronics.backend.enums.ProductReviewStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductReviewRepository
        extends JpaRepository<ProductReview, Long> {

    Page<ProductReview> findAllByProductIdAndStatusOrderByCreatedAtDesc(
            Long productId,
            ProductReviewStatus status,
            Pageable pageable
    );

    Page<ProductReview> findAllByUserIdOrderByCreatedAtDesc(
            Long userId,
            Pageable pageable
    );

    Page<ProductReview> findAllByStatusOrderByCreatedAtAsc(
            ProductReviewStatus status,
            Pageable pageable
    );

    boolean existsByOrderItemId(Long orderItemId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM ProductReview r WHERE r.id = :id")
    Optional<ProductReview> findByIdForUpdate(@Param("id") Long id);

    @Query("""
        SELECT COUNT(r), COALESCE(AVG(r.rating), 0)
        FROM ProductReview r
        WHERE r.product.id = :productId
        AND r.status = :status
        """)
        List<Object[]> getRatingSummary(
                @Param("productId") Long productId,
                @Param("status") ProductReviewStatus status
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("""
                SELECT r
                FROM ProductReview r
                WHERE r.user.id = :userId
                AND r.product.id = :productId
                """)
        Optional<ProductReview> findByUserIdAndProductIdForUpdate(
                @Param("userId") Long userId,
                @Param("productId") Long productId
        );
}
