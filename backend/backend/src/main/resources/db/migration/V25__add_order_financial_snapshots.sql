-- V25: Order and Order Item Financial Snapshots

-- 1. Add order-level discount breakdown.
-- Existing orders receive zero values.

ALTER TABLE orders
    ADD COLUMN product_discount_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00
        AFTER discount_amount,

    ADD COLUMN coupon_discount_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00
        AFTER product_discount_amount;


-- 2. Replace the order amount constraint with stricter financial rules.
-- Discounts must apply to merchandise subtotal, never shipping.

ALTER TABLE orders
    DROP CHECK chk_orders_amounts,

    ADD CONSTRAINT chk_orders_amounts
        CHECK (
            subtotal >= 0
            AND shipping_cost >= 0
            AND discount_amount >= 0
            AND product_discount_amount >= 0
            AND coupon_discount_amount >= 0
            AND discount_amount = product_discount_amount + coupon_discount_amount
            AND discount_amount <= subtotal
            AND total_amount = subtotal + shipping_cost - discount_amount
        );


-- 3. Add item-level discount allocation snapshots.

ALTER TABLE order_items
    ADD COLUMN product_discount_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00
        AFTER line_total,

    ADD COLUMN coupon_discount_amount DECIMAL(12,2) NOT NULL DEFAULT 0.00
        AFTER product_discount_amount,

    ADD COLUMN net_line_total DECIMAL(12,2) NOT NULL DEFAULT 0.00
        AFTER coupon_discount_amount;


-- 4. Backfill historical item totals.
-- Existing orders had no discounts, so net total equals gross line total.

UPDATE order_items
SET net_line_total = line_total;


-- 5. Enforce item-level financial consistency.

ALTER TABLE order_items
    ADD CONSTRAINT chk_order_items_discount_amounts
        CHECK (
            product_discount_amount >= 0
            AND coupon_discount_amount >= 0
            AND product_discount_amount + coupon_discount_amount <= line_total
            AND net_line_total = line_total
                - product_discount_amount
                - coupon_discount_amount
        );
