package com.electronics.backend.repository;

import com.electronics.backend.entity.MarketplaceListing;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface MarketplaceListingRepository extends JpaRepository<MarketplaceListing, Long> {
    String FEED_FILTER = """
          l.status = 'ACTIVE' AND l.seller.accountStatus = com.electronics.backend.enums.AccountStatus.ACTIVE AND l.seller.marketplaceRestricted = false
          AND (:excludeSellerId IS NULL OR l.seller.id <> :excludeSellerId)
          AND (:categorySlug IS NULL OR l.category.slug = :categorySlug)
          AND (:conditionType IS NULL OR l.condition = :conditionType)
          AND (:keyword IS NULL OR LOWER(l.title) LIKE LOWER(CONCAT('%', :keyword, '%'))
               OR LOWER(l.description) LIKE LOWER(CONCAT('%', :keyword, '%')))
          AND (:minPrice IS NULL OR l.price >= :minPrice)
          AND (:maxPrice IS NULL OR l.price <= :maxPrice)
          AND (
            ((:latitude IS NULL OR :longitude IS NULL) AND (:location IS NULL
                OR LOWER(l.city) LIKE LOWER(CONCAT('%', :location, '%'))
                OR LOWER(l.district) LIKE LOWER(CONCAT('%', :location, '%'))
                OR LOWER(COALESCE(l.division,'')) LIKE LOWER(CONCAT('%', :location, '%'))
                OR LOWER(l.country) LIKE LOWER(CONCAT('%', :location, '%'))))
            OR (:latitude IS NOT NULL AND :longitude IS NOT NULL AND (
                (l.latitude IS NOT NULL AND l.longitude IS NOT NULL AND 6371 * 2 * ASIN(SQRT(POWER(SIN(RADIANS(l.latitude - :latitude) / 2), 2) + COS(RADIANS(:latitude)) * COS(RADIANS(l.latitude)) * POWER(SIN(RADIANS(l.longitude - :longitude) / 2), 2))) <= :radiusKm)
                OR ((l.latitude IS NULL OR l.longitude IS NULL) AND (:location IS NULL
                    OR LOWER(l.city) LIKE LOWER(CONCAT('%', :location, '%'))
                    OR LOWER(l.district) LIKE LOWER(CONCAT('%', :location, '%'))
                    OR LOWER(COALESCE(l.division,'')) LIKE LOWER(CONCAT('%', :location, '%'))))))
          )
        """;

    String FEED_SELECT = "SELECT l FROM MarketplaceListing l JOIN FETCH l.seller JOIN FETCH l.category WHERE ";

    // Newest first, keyset (cursor) pagination.
    @Query(FEED_SELECT + FEED_FILTER + " AND (:cursor IS NULL OR l.id < :cursor) ORDER BY l.createdAt DESC, l.id DESC")
    List<MarketplaceListing> findPublicFeed(
        @Param("cursor") Long cursor,
        @Param("excludeSellerId") Long excludeSellerId,
        @Param("categorySlug") String categorySlug,
        @Param("conditionType") String conditionType,
        @Param("keyword") String keyword,
        @Param("location") String location,
        @Param("minPrice") java.math.BigDecimal minPrice,
        @Param("maxPrice") java.math.BigDecimal maxPrice,
        @Param("latitude") Double latitude,
        @Param("longitude") Double longitude,
        @Param("radiusKm") Double radiusKm,
        Pageable pageable
    );

    // Price sorts use offset pagination (page index passed through Pageable).
    @Query(value = FEED_SELECT + FEED_FILTER + " ORDER BY l.price ASC, l.id DESC",
           countQuery = "SELECT COUNT(l) FROM MarketplaceListing l WHERE " + FEED_FILTER)
    org.springframework.data.domain.Page<MarketplaceListing> findPublicFeedPriceAsc(
        @Param("excludeSellerId") Long excludeSellerId,
        @Param("categorySlug") String categorySlug,
        @Param("conditionType") String conditionType,
        @Param("keyword") String keyword,
        @Param("location") String location,
        @Param("minPrice") java.math.BigDecimal minPrice,
        @Param("maxPrice") java.math.BigDecimal maxPrice,
        @Param("latitude") Double latitude,
        @Param("longitude") Double longitude,
        @Param("radiusKm") Double radiusKm,
        Pageable pageable
    );

    @Query(value = FEED_SELECT + FEED_FILTER + " ORDER BY l.price DESC, l.id DESC",
           countQuery = "SELECT COUNT(l) FROM MarketplaceListing l WHERE " + FEED_FILTER)
    org.springframework.data.domain.Page<MarketplaceListing> findPublicFeedPriceDesc(
        @Param("excludeSellerId") Long excludeSellerId,
        @Param("categorySlug") String categorySlug,
        @Param("conditionType") String conditionType,
        @Param("keyword") String keyword,
        @Param("location") String location,
        @Param("minPrice") java.math.BigDecimal minPrice,
        @Param("maxPrice") java.math.BigDecimal maxPrice,
        @Param("latitude") Double latitude,
        @Param("longitude") Double longitude,
        @Param("radiusKm") Double radiusKm,
        Pageable pageable
    );

    @Query("SELECT COUNT(l) FROM MarketplaceListing l WHERE " + FEED_FILTER)
    long countPublicFeed(
        @Param("excludeSellerId") Long excludeSellerId,
        @Param("categorySlug") String categorySlug,
        @Param("conditionType") String conditionType,
        @Param("keyword") String keyword,
        @Param("location") String location,
        @Param("minPrice") java.math.BigDecimal minPrice,
        @Param("maxPrice") java.math.BigDecimal maxPrice,
        @Param("latitude") Double latitude,
        @Param("longitude") Double longitude,
        @Param("radiusKm") Double radiusKm
    );

    @Query("SELECT l FROM MarketplaceListing l JOIN FETCH l.seller JOIN FETCH l.category WHERE l.id = :id AND l.status = 'ACTIVE' AND l.seller.accountStatus = com.electronics.backend.enums.AccountStatus.ACTIVE AND l.seller.marketplaceRestricted = false")
    Optional<MarketplaceListing> findPublicById(@Param("id") Long id);

    @Query("SELECT l FROM MarketplaceListing l JOIN FETCH l.seller JOIN FETCH l.category WHERE l.seller.id = :sellerId AND l.status <> 'DELETED' ORDER BY l.createdAt DESC, l.id DESC")
    List<MarketplaceListing> findSellerListings(@Param("sellerId") Long sellerId, Pageable pageable);

    @Query("SELECT l FROM MarketplaceListing l JOIN FETCH l.seller JOIN FETCH l.category WHERE l.id = :id AND l.seller.id = :sellerId")
    Optional<MarketplaceListing> findOwnedListing(@Param("id") Long id, @Param("sellerId") Long sellerId);

}
