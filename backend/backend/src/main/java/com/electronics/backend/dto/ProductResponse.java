package com.electronics.backend.dto;

import com.electronics.backend.enums.ProductPriceStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record ProductResponse(

    Long id,
    String name,
    String slug,
    String sku,
    String description,

    // Original product price
    BigDecimal price,
    ProductPriceStatus priceStatus,

    // Active product discount information
    BigDecimal effectivePrice,
    BigDecimal discountAmount,
    BigDecimal discountPercentage,
    boolean discountActive,
    boolean flashSaleActive,
    Integer flashSaleRemainingQuantity,
    LocalDateTime flashSaleEndsAt,

    Integer stockQuantity,
    String imageUrl,

    Long categoryId,
    String categoryName,

    Long brandId,
    String brandName,

    boolean isActive,
    LocalDateTime createdAt,
    LocalDateTime updatedAt,

    List<ProductImageResponse> images,
    List<ProductSpecificationResponse> specifications

) {}