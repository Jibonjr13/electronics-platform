
-- =========================================================
-- V17: One Product Review Per Customer Per Product
-- =========================================================

-- 1. Identify duplicate reviews.
-- Prefer an APPROVED review as the canonical review.
-- If none is approved, prefer PENDING, then REJECTED.
-- Within the same status priority, keep the oldest review.

CREATE TEMPORARY TABLE tmp_product_review_merge (
    duplicate_review_id BIGINT UNSIGNED NOT NULL PRIMARY KEY,
    canonical_review_id BIGINT UNSIGNED NOT NULL
) ENGINE=InnoDB;

INSERT INTO tmp_product_review_merge (
    duplicate_review_id,
    canonical_review_id
)
SELECT
    ranked.id,
    ranked.canonical_id
FROM (
    SELECT
        id,
        FIRST_VALUE(id) OVER (
            PARTITION BY user_id, product_id
            ORDER BY
                CASE status
                    WHEN 'APPROVED' THEN 1
                    WHEN 'PENDING' THEN 2
                    ELSE 3
                END,
                created_at,
                id
        ) AS canonical_id,
        ROW_NUMBER() OVER (
            PARTITION BY user_id, product_id
            ORDER BY
                CASE status
                    WHEN 'APPROVED' THEN 1
                    WHEN 'PENDING' THEN 2
                    ELSE 3
                END,
                created_at,
                id
        ) AS row_num
    FROM product_reviews
) ranked
WHERE ranked.row_num > 1;


-- 2. Transfer likes to canonical reviews.
-- INSERT IGNORE prevents duplicate likes for the same user.

INSERT IGNORE INTO product_review_likes (
    review_id,
    user_id,
    created_at
)
SELECT
    merge_map.canonical_review_id,
    likes.user_id,
    likes.created_at
FROM product_review_likes likes
INNER JOIN tmp_product_review_merge merge_map
    ON merge_map.duplicate_review_id = likes.review_id;


-- 3. Transfer all comments and nested reply trees.
-- Comment IDs and parent_comment_id values remain unchanged.

UPDATE product_review_comments comments
INNER JOIN tmp_product_review_merge merge_map
    ON merge_map.duplicate_review_id = comments.review_id
SET comments.review_id = merge_map.canonical_review_id;


-- 4. Remove duplicate review rows after transferring interactions.

DELETE reviews
FROM product_reviews reviews
INNER JOIN tmp_product_review_merge merge_map
    ON merge_map.duplicate_review_id = reviews.id;


DROP TEMPORARY TABLE tmp_product_review_merge;


-- 5. Enforce lifetime one-review-per-customer-per-product.

ALTER TABLE product_reviews
    ADD CONSTRAINT uk_product_reviews_user_product
    UNIQUE (user_id, product_id);

-- Keep uk_product_reviews_order_item.
-- It continues preventing one order item from being linked
-- to multiple reviews.

-- End of V17
