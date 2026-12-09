
package com.electronics.backend.repository;

import com.electronics.backend.entity.Product;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.electronics.backend.dto.AdminLowStockProductResponse;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;

public interface ProductRepository
        extends JpaRepository<Product, Long>,
                JpaSpecificationExecutor<Product> {

    boolean existsBySlug(String slug);

    boolean existsBySku(String sku);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT p
        FROM Product p
        WHERE p.id = :productId
    """)
    Optional<Product> findByIdForUpdate(
        @Param("productId") Long productId
    );


    long countByIsActiveTrue();

    long countByIsActiveTrueAndStockQuantityLessThanEqual(Integer threshold);

    @Query("""
            SELECT new com.electronics.backend.dto.AdminLowStockProductResponse(
                p.id,
                p.name,
                p.sku,
                p.stockQuantity,
                p.price
            )
            FROM Product p
            WHERE p.isActive = true
            AND p.stockQuantity <= :threshold
            ORDER BY p.stockQuantity ASC, p.id ASC
            """)
    List<AdminLowStockProductResponse> findLowStockProducts(
            @Param("threshold") Integer threshold,
            Pageable pageable
    );
}
