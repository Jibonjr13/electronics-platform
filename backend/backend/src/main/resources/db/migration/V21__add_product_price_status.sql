-- Add explicit product price status.
-- Existing products automatically receive AVAILABLE.

ALTER TABLE products
    ADD COLUMN price_status VARCHAR(20)
    NOT NULL DEFAULT 'AVAILABLE'
    AFTER price;

-- TBA products must be allowed to have NULL price.
ALTER TABLE products
    MODIFY COLUMN price DECIMAL(12, 2) NULL;

-- Replace the old price-only constraint with a status-aware constraint.
ALTER TABLE products
    DROP CHECK chk_products_price;

ALTER TABLE products
    ADD CONSTRAINT chk_products_price_status
    CHECK (
        (
            price_status = 'AVAILABLE'
            AND price IS NOT NULL
            AND price >= 0
        )
        OR
        (
            price_status = 'TBA'
            AND price IS NULL
        )
    );