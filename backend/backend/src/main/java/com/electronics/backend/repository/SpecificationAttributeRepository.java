package com.electronics.backend.repository;

import com.electronics.backend.entity.SpecificationAttribute;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SpecificationAttributeRepository
        extends JpaRepository<SpecificationAttribute, Long> {

    boolean existsByCode(String code);

    boolean existsByCodeAndIdNot(String code, Long id);

    Optional<SpecificationAttribute> findByCode(String code);

    List<SpecificationAttribute> findAllByIsActiveTrue();
}