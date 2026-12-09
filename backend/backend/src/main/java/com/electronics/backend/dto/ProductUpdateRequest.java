package com.electronics.backend.dto;

import com.electronics.backend.enums.ProductPriceStatus;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record ProductUpdateRequest(

    @NotBlank
    @Size(max = 200)
    String name,

    @NotBlank
    @Size(max = 220)
    String slug,

    @NotBlank
    @Size(max = 100)
    String sku,

    String description,

    @DecimalMin("0.00")
    @Digits(integer = 10, fraction = 2)
    BigDecimal price,

    ProductPriceStatus priceStatus,

    @NotNull
    @PositiveOrZero
    Integer stockQuantity,

    @Size(max = 500)
    String imageUrl,

    @NotNull
    @Positive
    Long categoryId,

    @NotNull
    @Positive
    Long brandId,

    @NotNull
    Boolean isActive

) {

    public ProductUpdateRequest {
        if (priceStatus == null) {
            priceStatus = ProductPriceStatus.AVAILABLE;
        }
    }

    @AssertTrue(message = "AVAILABLE products require a non-negative price; TBA products must have a null price")
    public boolean isPriceConfigurationValid() {
        if (priceStatus == ProductPriceStatus.AVAILABLE) {
            return price != null && price.signum() >= 0;
        }

        if (priceStatus == ProductPriceStatus.TBA) {
            return price == null;
        }

        return false;
    }
}