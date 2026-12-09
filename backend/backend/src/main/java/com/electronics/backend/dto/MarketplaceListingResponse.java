package com.electronics.backend.dto;

import com.electronics.backend.entity.MarketplaceListing;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record MarketplaceListingResponse(
    Long id, String title, String description, BigDecimal price, String condition,
    String imageUrl, String category, String categorySlug, String city, String district,
    String division, String sellerName, String sellerUsername, String sellerAvatarUrl,
    Long sellerId, String status, Long viewCount, LocalDateTime createdAt, java.util.List<String> imageUrls, java.math.BigDecimal latitude, java.math.BigDecimal longitude
) {
    public static MarketplaceListingResponse from(MarketplaceListing listing) {
        return new MarketplaceListingResponse(
            listing.getId(), listing.getTitle(), listing.getDescription(), listing.getPrice(),
            listing.getCondition(), listing.getImageUrl(), listing.getCategory().getName(),
            listing.getCategory().getSlug(), listing.getCity(), listing.getDistrict(),
            listing.getDivision(), listing.getSeller().getName(), listing.getSeller().getUsername(),
            listing.getSeller().getAvatarUrl(), listing.getSeller().getId(), listing.getStatus(),
            listing.getViewCount(), listing.getCreatedAt(), listing.getImages() == null ? java.util.List.of() : listing.getImages().stream().map(com.electronics.backend.entity.MarketplaceListingImage::getImageUrl).toList(), listing.getLatitude(), listing.getLongitude()
        );
    }
}
