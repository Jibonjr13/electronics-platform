package com.electronics.backend.repository;

import com.electronics.backend.entity.MarketplaceSavedListing;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface MarketplaceSavedListingRepository extends JpaRepository<MarketplaceSavedListing, Long> {
    boolean existsByUserIdAndListingId(Long userId, Long listingId);
    Optional<MarketplaceSavedListing> findByUserIdAndListingId(Long userId, Long listingId);
    @Query("SELECT s FROM MarketplaceSavedListing s JOIN FETCH s.listing l JOIN FETCH l.seller JOIN FETCH l.category WHERE s.user.id = :userId AND l.status = 'ACTIVE' ORDER BY s.createdAt DESC")
    List<MarketplaceSavedListing> findSavedByUser(@Param("userId") Long userId, Pageable pageable);
}
