
-- =========================================================
-- V7: Checkout, Order, Payment and Transaction Tables
-- =========================================================


-- 1. ADDRESSES
CREATE TABLE addresses (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id BIGINT UNSIGNED NOT NULL,

    full_name VARCHAR(150) NOT NULL,
    phone VARCHAR(20) NOT NULL,
    address_line VARCHAR(255) NOT NULL,
    area VARCHAR(100) NULL,
    city VARCHAR(100) NOT NULL,
    district VARCHAR(100) NOT NULL,
    division VARCHAR(100) NULL,
    postal_code VARCHAR(20) NULL,
    country VARCHAR(100) NOT NULL,

    is_default BOOLEAN NOT NULL DEFAULT FALSE,

    default_user_id BIGINT UNSIGNED
        GENERATED ALWAYS AS (
            CASE
                WHEN is_default = TRUE THEN user_id
                ELSE NULL
            END
        ) STORED,

    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),

    UNIQUE KEY uk_addresses_default_user (default_user_id),

    INDEX idx_addresses_user (user_id),

    CONSTRAINT fk_addresses_user
        FOREIGN KEY (user_id) REFERENCES users(id)
        ON DELETE RESTRICT

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;


-- 2. ORDERS
CREATE TABLE orders (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,

    order_number VARCHAR(40) NOT NULL,
    user_id BIGINT UNSIGNED NOT NULL,
    shipping_address_id BIGINT UNSIGNED NULL,

    subtotal DECIMAL(12,2) NOT NULL,
    shipping_cost DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    discount_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    total_amount DECIMAL(12,2) NOT NULL,

    currency CHAR(3) NOT NULL DEFAULT 'BDT',

    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',

    stock_deducted BOOLEAN NOT NULL DEFAULT FALSE,

    expires_at DATETIME(6) NULL,

    -- Shipping address snapshot
    shipping_full_name VARCHAR(150) NOT NULL,
    shipping_phone VARCHAR(20) NOT NULL,
    shipping_address_line VARCHAR(255) NOT NULL,
    shipping_area VARCHAR(100) NULL,
    shipping_city VARCHAR(100) NOT NULL,
    shipping_district VARCHAR(100) NOT NULL,
    shipping_division VARCHAR(100) NULL,
    shipping_postal_code VARCHAR(20) NULL,
    shipping_country VARCHAR(100) NOT NULL,

    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),

    UNIQUE KEY uk_orders_order_number (order_number),

    INDEX idx_orders_user_created (user_id, created_at),
    INDEX idx_orders_status_created (status, created_at),
    INDEX idx_orders_shipping_address (shipping_address_id),
    INDEX idx_orders_expiration (status, expires_at),

    CONSTRAINT fk_orders_user
        FOREIGN KEY (user_id) REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_orders_address
        FOREIGN KEY (shipping_address_id) REFERENCES addresses(id)
        ON DELETE SET NULL,

    CONSTRAINT chk_orders_status
        CHECK (
            status IN (
                'PENDING',
                'CONFIRMED',
                'PROCESSING',
                'SHIPPED',
                'DELIVERED',
                'CANCELLED'
            )
        ),

    CONSTRAINT chk_orders_amounts
        CHECK (
            subtotal >= 0
            AND shipping_cost >= 0
            AND discount_amount >= 0
            AND discount_amount <= subtotal + shipping_cost
            AND total_amount = subtotal + shipping_cost - discount_amount
        ),

    CONSTRAINT chk_orders_currency
        CHECK (currency = 'BDT')

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;


-- 3. ORDER ITEMS
CREATE TABLE order_items (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,

    order_id BIGINT UNSIGNED NOT NULL,
    product_id BIGINT UNSIGNED NULL,

    product_name VARCHAR(200) NOT NULL,
    sku VARCHAR(100) NOT NULL,
    product_image_url VARCHAR(500) NULL,

    unit_price DECIMAL(12,2) NOT NULL,
    quantity INT UNSIGNED NOT NULL,
    line_total DECIMAL(12,2) NOT NULL,

    created_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),

    INDEX idx_order_items_order (order_id),
    INDEX idx_order_items_product (product_id),

    CONSTRAINT fk_order_items_order
        FOREIGN KEY (order_id) REFERENCES orders(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_order_items_product
        FOREIGN KEY (product_id) REFERENCES products(id)
        ON DELETE SET NULL,

    CONSTRAINT chk_order_items_quantity
        CHECK (quantity > 0),

    CONSTRAINT chk_order_items_amounts
        CHECK (
            unit_price >= 0
            AND line_total = unit_price * quantity
        )

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;


-- 4. ORDER STATUS HISTORY
CREATE TABLE order_status_history (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,

    order_id BIGINT UNSIGNED NOT NULL,

    previous_status VARCHAR(30) NULL,
    new_status VARCHAR(30) NOT NULL,

    changed_by_user_id BIGINT UNSIGNED NULL,

    actor_type VARCHAR(20) NOT NULL,

    reason VARCHAR(500) NULL,

    created_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),

    INDEX idx_order_status_history_order (
        order_id,
        created_at
    ),

    INDEX idx_order_status_history_actor (
        changed_by_user_id
    ),

    CONSTRAINT fk_order_status_history_order
        FOREIGN KEY (order_id) REFERENCES orders(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_order_status_history_user
        FOREIGN KEY (changed_by_user_id) REFERENCES users(id)
        ON DELETE SET NULL,

    CONSTRAINT chk_order_history_previous_status
        CHECK (
            previous_status IS NULL
            OR previous_status IN (
                'PENDING',
                'CONFIRMED',
                'PROCESSING',
                'SHIPPED',
                'DELIVERED',
                'CANCELLED'
            )
        ),

    CONSTRAINT chk_order_history_new_status
        CHECK (
            new_status IN (
                'PENDING',
                'CONFIRMED',
                'PROCESSING',
                'SHIPPED',
                'DELIVERED',
                'CANCELLED'
            )
        ),

    CONSTRAINT chk_order_history_actor
        CHECK (
            actor_type IN (
                'CUSTOMER',
                'ADMIN',
                'SYSTEM'
            )
        )

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;


-- 5. PAYMENTS
CREATE TABLE payments (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,

    order_id BIGINT UNSIGNED NOT NULL,

    payment_method VARCHAR(30) NOT NULL,
    gateway VARCHAR(50) NULL,
    gateway_channel VARCHAR(50) NULL,

    amount DECIMAL(12,2) NOT NULL,
    amount_paid DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    amount_refunded DECIMAL(12,2) NOT NULL DEFAULT 0.00,

    currency CHAR(3) NOT NULL DEFAULT 'BDT',

    status VARCHAR(30) NOT NULL DEFAULT 'UNPAID',

    paid_at DATETIME(6) NULL,

    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),

    UNIQUE KEY uk_payments_order (order_id),

    INDEX idx_payments_status (status),

    CONSTRAINT fk_payments_order
        FOREIGN KEY (order_id) REFERENCES orders(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_payments_method
        CHECK (
            payment_method IN (
                'COD',
                'ONLINE'
            )
        ),

    CONSTRAINT chk_payments_status
        CHECK (
            status IN (
                'UNPAID',
                'PENDING',
                'PAID',
                'FAILED',
                'CANCELLED',
                'PARTIALLY_REFUNDED',
                'REFUNDED'
            )
        ),

    CONSTRAINT chk_payments_gateway
        CHECK (
            (payment_method = 'COD' AND gateway IS NULL)
            OR
            (payment_method = 'ONLINE' AND gateway IS NOT NULL)
        ),

    CONSTRAINT chk_payments_amounts
        CHECK (
            amount > 0
            AND amount_paid >= 0
            AND amount_refunded >= 0
            AND amount_refunded <= amount_paid
            AND amount_paid <= amount
        ),

    CONSTRAINT chk_payments_currency
        CHECK (currency = 'BDT')

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;


-- 6. PAYMENT TRANSACTIONS
CREATE TABLE payment_transactions (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,

    payment_id BIGINT UNSIGNED NOT NULL,

    transaction_type VARCHAR(20) NOT NULL,

    gateway VARCHAR(50) NOT NULL,

    tran_id VARCHAR(100) NOT NULL,
    val_id VARCHAR(100) NULL,
    gateway_reference VARCHAR(150) NULL,

    idempotency_key VARCHAR(100) NULL,

    amount DECIMAL(12,2) NOT NULL,
    currency CHAR(3) NOT NULL DEFAULT 'BDT',

    status VARCHAR(30) NOT NULL DEFAULT 'INITIATED',

    failure_reason VARCHAR(500) NULL,

    gateway_response JSON NULL,

    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,

    PRIMARY KEY (id),

    UNIQUE KEY uk_payment_transactions_tran_id (tran_id),
    UNIQUE KEY uk_payment_transactions_idempotency (idempotency_key),

    INDEX idx_payment_transactions_payment (
        payment_id,
        created_at
    ),

    INDEX idx_payment_transactions_val_id (val_id),
    INDEX idx_payment_transactions_status (status),

    CONSTRAINT fk_payment_transactions_payment
        FOREIGN KEY (payment_id) REFERENCES payments(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_payment_transactions_type
        CHECK (
            transaction_type IN (
                'PAYMENT',
                'REFUND'
            )
        ),

    CONSTRAINT chk_payment_transactions_status
        CHECK (
            status IN (
                'INITIATED',
                'PENDING',
                'SUCCESS',
                'FAILED',
                'CANCELLED'
            )
        ),

    CONSTRAINT chk_payment_transactions_amount
        CHECK (amount > 0),

    CONSTRAINT chk_payment_transactions_currency
        CHECK (currency = 'BDT')

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;
