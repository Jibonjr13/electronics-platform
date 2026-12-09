package com.electronics.backend.repository;

import com.electronics.backend.entity.ProductSpecification;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductSpecificationRepository
        extends JpaRepository<ProductSpecification, Long> {

    List<ProductSpecification> findAllByProduct_Id(Long productId);

    @EntityGraph(attributePaths = {"attribute", "option"})
    List<ProductSpecification> findAllByProduct_IdIn(List<Long> productIds);

    Optional<ProductSpecification> findByProduct_IdAndAttribute_Id(
            Long productId,
            Long attributeId
    );

    boolean existsByProduct_IdAndAttribute_Id(Long productId, Long attributeId);

    boolean existsByAttribute_Id(Long attributeId);
}