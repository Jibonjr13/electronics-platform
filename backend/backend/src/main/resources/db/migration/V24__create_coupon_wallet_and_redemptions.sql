-- V24: Coupon Eligibility, Wallet and Redemption Lifecycle

-- 1. Extend coupon configuration and add concurrency-safe usage counters.

ALTER TABLE coupons
    ADD COLUMN is_collectible BOOLEAN NOT NULL DEFAULT FALSE
        AFTER allow_product_discounts,

    ADD COLUMN allow_wallet_restoration BOOLEAN NOT NULL DEFAULT FALSE
        AFTER is_collectible,

    ADD COLUMN reserved_usage_count BIGINT UNSIGNED NOT NULL DEFAULT 0
        AFTER usage_limit,

    ADD COLUMN redeemed_usage_count BIGINT UNSIGNED NOT NULL DEFAULT 0
        AFTER reserved_usage_count,

    ADD CONSTRAINT chk_coupons_usage_counters
        CHECK (
            usage_limit IS NULL
            OR reserved_usage_count + redeemed_usage_count <= usage_limit
        ),

    ADD CONSTRAINT chk_coupons_wallet_restoration
        CHECK (
            allow_wallet_restoration = FALSE
            OR is_collectible = TRUE
        );


-- 2. Product-specific coupon eligibility.

CREATE TABLE coupon_products (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    coupon_id BIGINT UNSIGNED NOT NULL,
    product_id BIGINT UNSIGNED NOT NULL,
    is_excluded BOOLEAN NOT NULL DEFAULT FALSE,

    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    UNIQUE KEY uk_coupon_products_coupon_product
        (coupon_id, product_id),

    INDEX idx_coupon_products_product (product_id),

    CONSTRAINT fk_coupon_products_coupon
        FOREIGN KEY (coupon_id) REFERENCES coupons(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_coupon_products_product
        FOREIGN KEY (product_id) REFERENCES products(id)
        ON DELETE RESTRICT

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;


-- 3. Category-specific coupon eligibility.

CREATE TABLE coupon_categories (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    coupon_id BIGINT UNSIGNED NOT NULL,
    category_id BIGINT UNSIGNED NOT NULL,
    is_excluded BOOLEAN NOT NULL DEFAULT FALSE,

    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    UNIQUE KEY uk_coupon_categories_coupon_category
        (coupon_id, category_id),

    INDEX idx_coupon_categories_category (category_id),

    CONSTRAINT fk_coupon_categories_coupon
        FOREIGN KEY (coupon_id) REFERENCES coupons(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_coupon_categories_category
        FOREIGN KEY (category_id) REFERENCES categories(id)
        ON DELETE RESTRICT

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;


-- 4. Brand-specific coupon eligibility.

CREATE TABLE coupon_brands (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    coupon_id BIGINT UNSIGNED NOT NULL,
    brand_id BIGINT UNSIGNED NOT NULL,
    is_excluded BOOLEAN NOT NULL DEFAULT FALSE,

    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    UNIQUE KEY uk_coupon_brands_coupon_brand
        (coupon_id, brand_id),

    INDEX idx_coupon_brands_brand (brand_id),

    CONSTRAINT fk_coupon_brands_coupon
        FOREIGN KEY (coupon_id) REFERENCES coupons(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_coupon_brands_brand
        FOREIGN KEY (brand_id) REFERENCES brands(id)
        ON DELETE RESTRICT

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;


-- 5. Customer voucher wallet.

CREATE TABLE customer_vouchers (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,

    coupon_id BIGINT UNSIGNED NOT NULL,
    customer_id BIGINT UNSIGNED NOT NULL,

    status VARCHAR(20) NOT NULL DEFAULT 'AVAILABLE',

    reserved_order_id BIGINT UNSIGNED NULL,
    redeemed_order_id BIGINT UNSIGNED NULL,

    collected_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    UNIQUE KEY uk_customer_vouchers_coupon_customer
        (coupon_id, customer_id),

    UNIQUE KEY uk_customer_vouchers_reserved_order
        (reserved_order_id),

    UNIQUE KEY uk_customer_vouchers_redeemed_order
        (redeemed_order_id),

    INDEX idx_customer_vouchers_customer_status
        (customer_id, status),

    INDEX idx_customer_vouchers_coupon_status
        (coupon_id, status),

    CONSTRAINT fk_customer_vouchers_coupon
        FOREIGN KEY (coupon_id) REFERENCES coupons(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_customer_vouchers_customer
        FOREIGN KEY (customer_id) REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_customer_vouchers_reserved_order
        FOREIGN KEY (reserved_order_id) REFERENCES orders(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_customer_vouchers_redeemed_order
        FOREIGN KEY (redeemed_order_id) REFERENCES orders(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_customer_vouchers_status
        CHECK (status IN ('AVAILABLE', 'RESERVED', 'REDEEMED', 'EXPIRED')),

    CONSTRAINT chk_customer_vouchers_order_state
        CHECK (
            (
                status = 'AVAILABLE'
                AND reserved_order_id IS NULL
                AND redeemed_order_id IS NULL
            )
            OR
            (
                status = 'RESERVED'
                AND reserved_order_id IS NOT NULL
                AND redeemed_order_id IS NULL
            )
            OR
            (
                status = 'REDEEMED'
                AND reserved_order_id IS NULL
                AND redeemed_order_id IS NOT NULL
            )
            OR
            (
                status = 'EXPIRED'
                AND reserved_order_id IS NULL
                AND redeemed_order_id IS NULL
            )
        )

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;


-- 6. Coupon reservation and redemption history.

CREATE TABLE coupon_redemptions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,

    coupon_id BIGINT UNSIGNED NOT NULL,
    customer_id BIGINT UNSIGNED NOT NULL,
    order_id BIGINT UNSIGNED NOT NULL,

    wallet_voucher_id BIGINT UNSIGNED NULL,

    coupon_code_snapshot VARCHAR(60)
        CHARACTER SET ascii COLLATE ascii_bin NOT NULL,

    discount_amount DECIMAL(12,2) NOT NULL,

    status VARCHAR(20) NOT NULL DEFAULT 'RESERVED',

    reserved_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    redeemed_at DATETIME(6) NULL,
    released_at DATETIME(6) NULL,
    restored_at DATETIME(6) NULL,

    restoration_reason VARCHAR(500) NULL,

    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    UNIQUE KEY uk_coupon_redemptions_order (order_id),

    INDEX idx_coupon_redemptions_coupon_status
        (coupon_id, status),

    INDEX idx_coupon_redemptions_customer_coupon_status
        (customer_id, coupon_id, status),

    INDEX idx_coupon_redemptions_wallet_voucher
        (wallet_voucher_id),

    CONSTRAINT fk_coupon_redemptions_coupon
        FOREIGN KEY (coupon_id) REFERENCES coupons(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_coupon_redemptions_customer
        FOREIGN KEY (customer_id) REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_coupon_redemptions_order
        FOREIGN KEY (order_id) REFERENCES orders(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_coupon_redemptions_wallet_voucher
        FOREIGN KEY (wallet_voucher_id) REFERENCES customer_vouchers(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_coupon_redemptions_amount
        CHECK (discount_amount > 0),

    CONSTRAINT chk_coupon_redemptions_status
        CHECK (status IN ('RESERVED', 'REDEEMED', 'RELEASED', 'RESTORED')),

    CONSTRAINT chk_coupon_redemptions_timestamps
        CHECK (
            (
                status = 'RESERVED'
                AND redeemed_at IS NULL
                AND released_at IS NULL
                AND restored_at IS NULL
            )
            OR
            (
                status = 'REDEEMED'
                AND redeemed_at IS NOT NULL
                AND released_at IS NULL
                AND restored_at IS NULL
            )
            OR
            (
                status = 'RELEASED'
                AND redeemed_at IS NULL
                AND released_at IS NOT NULL
                AND restored_at IS NULL
            )
            OR
            (
                status = 'RESTORED'
                AND wallet_voucher_id IS NOT NULL
                AND redeemed_at IS NOT NULL
                AND released_at IS NULL
                AND restored_at IS NOT NULL
            )
        )

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;
