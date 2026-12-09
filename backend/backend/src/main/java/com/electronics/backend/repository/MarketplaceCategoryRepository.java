package com.electronics.backend.repository;

import com.electronics.backend.entity.MarketplaceCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface MarketplaceCategoryRepository extends JpaRepository<MarketplaceCategory, Long> {
    List<MarketplaceCategory> findAllByActiveTrueOrderBySortOrderAscNameAsc();
}
