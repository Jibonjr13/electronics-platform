
package com.electronics.backend.dto;

import java.time.LocalDateTime;

public record ProductImageResponse(

    Long id,
    Long productId,
    String imageUrl,
    String altText,
    Integer displayOrder,
    boolean isPrimary,
    LocalDateTime createdAt,
    LocalDateTime updatedAt

) {}
