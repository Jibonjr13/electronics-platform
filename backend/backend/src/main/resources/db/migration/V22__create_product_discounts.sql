-- V22: Product Discounts

CREATE TABLE product_discounts (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    product_id BIGINT UNSIGNED NOT NULL,

    discount_type VARCHAR(20) NOT NULL,
    discount_value DECIMAL(12,2) NOT NULL,

    starts_at DATETIME(6) NOT NULL,
    ends_at DATETIME(6) NOT NULL,

    status VARCHAR(20) NOT NULL DEFAULT 'ENABLED',

    enabled_product_id BIGINT UNSIGNED
        GENERATED ALWAYS AS (
            CASE
                WHEN status = 'ENABLED' THEN product_id
                ELSE NULL
            END
        ) STORED,

    created_by BIGINT UNSIGNED NULL,
    updated_by BIGINT UNSIGNED NULL,

    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    UNIQUE KEY uk_product_discounts_enabled_product (enabled_product_id),

    INDEX idx_product_discounts_product (product_id),
    INDEX idx_product_discounts_status_dates (status, starts_at, ends_at),

    CONSTRAINT fk_product_discounts_product
        FOREIGN KEY (product_id) REFERENCES products(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_product_discounts_created_by
        FOREIGN KEY (created_by) REFERENCES users(id)
        ON DELETE SET NULL,

    CONSTRAINT fk_product_discounts_updated_by
        FOREIGN KEY (updated_by) REFERENCES users(id)
        ON DELETE SET NULL,

    CONSTRAINT chk_product_discounts_type
        CHECK (discount_type IN ('PERCENTAGE', 'FIXED_AMOUNT')),

    CONSTRAINT chk_product_discounts_value
        CHECK (
            discount_value > 0
            AND (
                (discount_type = 'PERCENTAGE' AND discount_value <= 100)
                OR discount_type = 'FIXED_AMOUNT'
            )
        ),

    CONSTRAINT chk_product_discounts_dates
        CHECK (starts_at < ends_at),

    CONSTRAINT chk_product_discounts_status
        CHECK (status IN ('ENABLED', 'DISABLED'))

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;