
-- =========================================================
-- V14: Product Image Gallery
-- =========================================================

CREATE TABLE product_images (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,

    product_id BIGINT UNSIGNED NOT NULL,

    image_url VARCHAR(500) NOT NULL,
    alt_text VARCHAR(255) NULL,

    display_order INT UNSIGNED NOT NULL DEFAULT 0,
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,

    -- A product can have only one primary image.
    -- Non-primary images produce NULL, which allows multiple rows.
    primary_product_id BIGINT UNSIGNED
        GENERATED ALWAYS AS (
            CASE
                WHEN is_primary = TRUE THEN product_id
                ELSE NULL
            END
        ) STORED,

    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),

    UNIQUE KEY uk_product_images_primary (primary_product_id),

    INDEX idx_product_images_gallery (
        product_id,
        display_order,
        id
    ),

    CONSTRAINT fk_product_images_product
        FOREIGN KEY (product_id)
        REFERENCES products(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_product_images_url
        CHECK (CHAR_LENGTH(TRIM(image_url)) > 0)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;


-- Migrate existing product images into the gallery.
-- Preserve the existing image as the primary image.
INSERT INTO product_images (
    product_id,
    image_url,
    alt_text,
    display_order,
    is_primary,
    created_at,
    updated_at
)
SELECT
    id,
    image_url,
    CONCAT(name, ' - Main Image'),
    0,
    TRUE,
    created_at,
    updated_at
FROM products
WHERE image_url IS NOT NULL
  AND TRIM(image_url) <> '';
