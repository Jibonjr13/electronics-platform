
-- =========================================================
-- V13: Shipping Management and Product Reviews
-- =========================================================


-- 1. SHIPPING METHODS
CREATE TABLE shipping_methods (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,

    name VARCHAR(100) NOT NULL,
    description VARCHAR(500) NULL,

    delivery_charge DECIMAL(12,2) NOT NULL,

    estimated_min_days INT UNSIGNED NOT NULL,
    estimated_max_days INT UNSIGNED NOT NULL,

    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    is_default BOOLEAN NOT NULL DEFAULT FALSE,

    -- Only one active default shipping method is allowed.
    -- TINYINT avoids referencing AUTO_INCREMENT id.
    default_active_flag TINYINT
        GENERATED ALWAYS AS (
            CASE
                WHEN is_active = TRUE AND is_default = TRUE
                THEN 1
                ELSE NULL
            END
        ) STORED,

    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),

    UNIQUE KEY uk_shipping_methods_default (default_active_flag),

    INDEX idx_shipping_methods_active (is_active),

    CONSTRAINT chk_shipping_methods_charge
        CHECK (delivery_charge >= 0),

    CONSTRAINT chk_shipping_methods_days
        CHECK (
            estimated_min_days > 0
            AND estimated_max_days >= estimated_min_days
        )

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;


-- Default method: preserves the existing BDT 100 checkout charge.
INSERT INTO shipping_methods (
    name,
    description,
    delivery_charge,
    estimated_min_days,
    estimated_max_days,
    is_active,
    is_default,
    created_at,
    updated_at
)
VALUES (
    'Standard Delivery',
    'Standard home delivery',
    100.00,
    3,
    5,
    TRUE,
    TRUE,
    CURRENT_TIMESTAMP(6),
    CURRENT_TIMESTAMP(6)
);


-- 2. ADD SHIPPING METHOD SNAPSHOT TO ORDERS
ALTER TABLE orders
    ADD COLUMN shipping_method_id BIGINT UNSIGNED NULL,
    ADD COLUMN shipping_method_name VARCHAR(100) NULL,
    ADD INDEX idx_orders_shipping_method (shipping_method_id),
    ADD CONSTRAINT fk_orders_shipping_method
        FOREIGN KEY (shipping_method_id)
        REFERENCES shipping_methods(id)
        ON DELETE RESTRICT;


-- 3. SHIPMENTS
CREATE TABLE shipments (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,

    order_id BIGINT UNSIGNED NOT NULL,

    carrier_name VARCHAR(100) NULL,
    tracking_number VARCHAR(150) NULL,
    tracking_url VARCHAR(500) NULL,

    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',

    estimated_delivery_at DATETIME(6) NULL,
    delivered_at DATETIME(6) NULL,

    notes VARCHAR(1000) NULL,

    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),

    UNIQUE KEY uk_shipments_order (order_id),
    UNIQUE KEY uk_shipments_tracking_number (tracking_number),

    INDEX idx_shipments_status_created (status, created_at),

    CONSTRAINT fk_shipments_order
        FOREIGN KEY (order_id)
        REFERENCES orders(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_shipments_status
        CHECK (
            status IN (
                'PENDING',
                'PREPARING',
                'SHIPPED',
                'IN_TRANSIT',
                'OUT_FOR_DELIVERY',
                'DELIVERED',
                'FAILED',
                'RETURNED',
                'CANCELLED'
            )
        )

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;


-- 4. SHIPMENT TRACKING EVENTS
CREATE TABLE shipment_tracking_events (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,

    shipment_id BIGINT UNSIGNED NOT NULL,

    status VARCHAR(30) NOT NULL,
    description VARCHAR(500) NOT NULL,
    location VARCHAR(200) NULL,

    created_by_user_id BIGINT UNSIGNED NULL,

    created_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),

    INDEX idx_shipment_events_timeline (
        shipment_id,
        created_at
    ),

    CONSTRAINT fk_shipment_events_shipment
        FOREIGN KEY (shipment_id)
        REFERENCES shipments(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_shipment_events_user
        FOREIGN KEY (created_by_user_id)
        REFERENCES users(id)
        ON DELETE SET NULL,

    CONSTRAINT chk_shipment_events_status
        CHECK (
            status IN (
                'PENDING',
                'PREPARING',
                'SHIPPED',
                'IN_TRANSIT',
                'OUT_FOR_DELIVERY',
                'DELIVERED',
                'FAILED',
                'RETURNED',
                'CANCELLED'
            )
        )

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;


-- 5. PRODUCT REVIEWS
CREATE TABLE product_reviews (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,

    product_id BIGINT UNSIGNED NOT NULL,
    user_id BIGINT UNSIGNED NOT NULL,
    order_item_id BIGINT UNSIGNED NOT NULL,

    rating TINYINT UNSIGNED NOT NULL,

    title VARCHAR(150) NULL,
    comment VARCHAR(2000) NULL,

    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',

    moderated_by_user_id BIGINT UNSIGNED NULL,
    moderated_at DATETIME(6) NULL,
    moderation_reason VARCHAR(500) NULL,

    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),

    UNIQUE KEY uk_product_reviews_order_item (order_item_id),

    INDEX idx_product_reviews_public (
        product_id,
        status,
        created_at
    ),

    INDEX idx_product_reviews_user (
        user_id,
        created_at
    ),

    INDEX idx_product_reviews_moderation (
        status,
        created_at
    ),

    CONSTRAINT fk_product_reviews_product
        FOREIGN KEY (product_id)
        REFERENCES products(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_product_reviews_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_product_reviews_order_item
        FOREIGN KEY (order_item_id)
        REFERENCES order_items(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_product_reviews_moderator
        FOREIGN KEY (moderated_by_user_id)
        REFERENCES users(id)
        ON DELETE SET NULL,

    CONSTRAINT chk_product_reviews_rating
        CHECK (rating BETWEEN 1 AND 5),

    CONSTRAINT chk_product_reviews_status
        CHECK (
            status IN (
                'PENDING',
                'APPROVED',
                'REJECTED'
            )
        )

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;
