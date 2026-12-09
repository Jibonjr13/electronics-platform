ALTER TABLE orders
ADD COLUMN checkout_idempotency_key VARCHAR(100) NULL,
ADD UNIQUE KEY uk_orders_checkout_idempotency (
    checkout_idempotency_key
);