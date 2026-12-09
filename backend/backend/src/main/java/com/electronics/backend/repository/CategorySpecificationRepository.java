package com.electronics.backend.repository;

import com.electronics.backend.entity.CategorySpecification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CategorySpecificationRepository
        extends JpaRepository<CategorySpecification, Long> {

    List<CategorySpecification> findAllByCategory_IdOrderBySortOrderAsc(Long categoryId);

    boolean existsByCategory_IdAndAttribute_Id(Long categoryId, Long attributeId);

    boolean existsByCategory_IdAndAttribute_IdAndIdNot(
        Long categoryId,
        Long attributeId,
        Long id
    );
}