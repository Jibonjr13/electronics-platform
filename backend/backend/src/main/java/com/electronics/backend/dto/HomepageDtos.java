package com.electronics.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class HomepageDtos {

    private HomepageDtos() {
    }

    // =========================
    // Banner DTOs
    // =========================

    public record BannerRequest(
            String title,
            String desktopImageUrl,
            String mobileImageUrl,
            String targetUrl,
            Integer displayOrder,
            Boolean enabled,
            LocalDateTime startsAt,
            LocalDateTime endsAt
    ) {
    }

    public record BannerResponse(
            Long id,
            String title,
            String desktopImageUrl,
            String mobileImageUrl,
            String targetUrl,
            Integer displayOrder,
            boolean enabled,
            LocalDateTime startsAt,
            LocalDateTime endsAt
    ) {
    }

    // =========================
    // Announcement DTOs
    // =========================

    public record AnnouncementRequest(
            String message,
            String targetUrl,
            Boolean enabled,
            LocalDateTime startsAt,
            LocalDateTime endsAt
    ) {
    }

    public record AnnouncementResponse(
            Long id,
            String message,
            String targetUrl,
            boolean enabled,
            LocalDateTime startsAt,
            LocalDateTime endsAt
    ) {
    }

    // =========================
    // App Download DTOs
    // =========================

    public record AppRequest(
            Boolean enabled,
            String qrImageUrl,
            String playStoreUrl,
            String appStoreUrl,
            String webAppUrl
    ) {
    }

    public record AppResponse(
            boolean enabled,
            String qrImageUrl,
            String playStoreUrl,
            String appStoreUrl,
            String webAppUrl
    ) {
    }

    // =========================
    // Flash Sale DTOs
    // =========================

    public record FlashSaleItemRequest(
            Long productId,
            BigDecimal salePrice,
            Integer quantityLimit
    ) {
    }

    public record FlashSaleRequest(
            String name,
            String description,
            LocalDateTime startsAt,
            LocalDateTime endsAt,
            String status,
            Integer displayOrder,
            List<FlashSaleItemRequest> items
    ) {
    }

    public record FlashSaleItemResponse(
            Long id,
            Long productId,
            String productName,
            String imageUrl,
            BigDecimal originalPrice,
            BigDecimal salePrice,
            BigDecimal effectivePrice,
            Integer quantityLimit,
            Integer soldQuantity,
            Integer remainingQuantity,
            Integer discountPercentage,
            Integer stockQuantity,
            boolean active
    ) {
    }

    public record FlashSaleResponse(
            Long id,
            String name,
            String description,
            LocalDateTime startsAt,
            LocalDateTime endsAt,
            String status,
            Integer displayOrder,
            List<FlashSaleItemResponse> items
    ) {
    }

    // =========================
    // Homepage DTO
    // =========================

    public record HomepageResponse(
            List<BannerResponse> banners,
            AnnouncementResponse announcement,
            AppResponse appDownload,
            List<FlashSaleResponse> flashSales
    ) {
    }
}