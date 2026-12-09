package com.electronics.backend.repository;

import com.electronics.backend.entity.SpecificationOption;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SpecificationOptionRepository
        extends JpaRepository<SpecificationOption, Long> {

    List<SpecificationOption> findAllByAttribute_IdOrderBySortOrderAsc(Long attributeId);
    boolean existsByAttribute_Id(Long attributeId);

    boolean existsByAttribute_IdAndValue(Long attributeId, String value);

    boolean existsByAttribute_IdAndValueIgnoreCase(
            Long attributeId,
            String value
    );

    boolean existsByAttribute_IdAndValueIgnoreCaseAndIdNot(
            Long attributeId,
            String value,
            Long id
    );
}