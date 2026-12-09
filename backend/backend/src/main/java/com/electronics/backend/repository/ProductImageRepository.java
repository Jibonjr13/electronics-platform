package com.electronics.backend.repository;

import com.electronics.backend.entity.ProductImage;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ProductImageRepository
        extends JpaRepository<ProductImage, Long> {

    List<ProductImage> findByProductIdOrderByDisplayOrderAscIdAsc(
        Long productId
    );

    Optional<ProductImage> findByIdAndProductId(
        Long id,
        Long productId
    );

    Optional<ProductImage> findByProductIdAndIsPrimaryTrue(
        Long productId
    );

    boolean existsByProductId(Long productId);

    @Query("""
        SELECT image
        FROM ProductImage image
        WHERE image.product.id IN :productIds
        ORDER BY image.product.id ASC,
                 image.displayOrder ASC,
                 image.id ASC
        """)
    List<ProductImage> findAllByProductIds(
        @Param("productIds") Collection<Long> productIds
    );
}