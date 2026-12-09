-- V23: Coupon Definitions

CREATE TABLE coupons (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,

    code VARCHAR(60)
        CHARACTER SET ascii COLLATE ascii_bin NOT NULL,

    name VARCHAR(150) NOT NULL,
    description VARCHAR(1000) NULL,

    discount_type VARCHAR(20) NOT NULL,
    discount_value DECIMAL(12,2) NOT NULL,
    max_discount_amount DECIMAL(12,2) NULL,

    min_order_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,

    usage_limit BIGINT UNSIGNED NULL,
    per_customer_limit INT UNSIGNED NULL,

    allow_product_discounts BOOLEAN NOT NULL DEFAULT FALSE,

    starts_at DATETIME(6) NOT NULL,
    ends_at DATETIME(6) NOT NULL,

    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',

    created_by BIGINT UNSIGNED NULL,
    updated_by BIGINT UNSIGNED NULL,

    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    UNIQUE KEY uk_coupons_code (code),

    INDEX idx_coupons_status_dates (status, starts_at, ends_at),

    CONSTRAINT fk_coupons_created_by
        FOREIGN KEY (created_by) REFERENCES users(id)
        ON DELETE SET NULL,

    CONSTRAINT fk_coupons_updated_by
        FOREIGN KEY (updated_by) REFERENCES users(id)
        ON DELETE SET NULL,

    CONSTRAINT chk_coupons_discount_type
        CHECK (discount_type IN ('PERCENTAGE', 'FIXED_AMOUNT')),

    CONSTRAINT chk_coupons_discount_value
        CHECK (
            discount_value > 0
            AND (
                (discount_type = 'PERCENTAGE' AND discount_value <= 100)
                OR discount_type = 'FIXED_AMOUNT'
            )
        ),

    CONSTRAINT chk_coupons_max_discount
        CHECK (
            (
                discount_type = 'PERCENTAGE'
                AND (
                    max_discount_amount IS NULL
                    OR max_discount_amount > 0
                )
            )
            OR
            (
                discount_type = 'FIXED_AMOUNT'
                AND max_discount_amount IS NULL
            )
        ),

    CONSTRAINT chk_coupons_min_order
        CHECK (min_order_amount >= 0),

    CONSTRAINT chk_coupons_usage_limit
        CHECK (usage_limit IS NULL OR usage_limit > 0),

    CONSTRAINT chk_coupons_customer_limit
        CHECK (per_customer_limit IS NULL OR per_customer_limit > 0),

    CONSTRAINT chk_coupons_dates
        CHECK (starts_at < ends_at),

    CONSTRAINT chk_coupons_status
        CHECK (status IN ('ACTIVE', 'INACTIVE'))

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;