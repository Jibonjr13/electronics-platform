package com.electronics.backend.repository;

import com.electronics.backend.entity.ProductDiscount;
import com.electronics.backend.enums.DiscountStatus;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ProductDiscountRepository
        extends JpaRepository<ProductDiscount, Long> {

    boolean existsByProduct_IdAndStatus(
            Long productId,
            DiscountStatus status
    );

    Optional<ProductDiscount> findByProduct_IdAndStatus(
            Long productId,
            DiscountStatus status
    );

    List<ProductDiscount> findAllByStatusOrderByCreatedAtDesc(
            DiscountStatus status
    );

    List<ProductDiscount> findAllByProduct_IdOrderByCreatedAtDesc(
            Long productId
    );

    @Query("""
        SELECT d
        FROM ProductDiscount d
        JOIN FETCH d.product p
        WHERE p.id IN :productIds
          AND d.status = :status
          AND d.startsAt <= :now
          AND d.endsAt > :now
    """)
    List<ProductDiscount> findActiveDiscounts(
            @Param("productIds") List<Long> productIds,
            @Param("status") DiscountStatus status,
            @Param("now") LocalDateTime now
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT d
        FROM ProductDiscount d
        WHERE d.id = :id
    """)
    Optional<ProductDiscount> findByIdForUpdate(
            @Param("id") Long id
    );
}