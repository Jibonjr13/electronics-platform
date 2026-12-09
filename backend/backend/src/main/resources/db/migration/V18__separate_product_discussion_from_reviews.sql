
-- =========================================================
-- V18: Separate Product Discussion from Product Reviews
-- Preserve existing comments, replies and likes.
-- =========================================================

-- 1. Add nullable product reference temporarily.
ALTER TABLE product_review_comments
    ADD COLUMN product_id BIGINT UNSIGNED NULL
    AFTER id;

-- 2. Migrate existing comments to their associated products.
UPDATE product_review_comments comments
INNER JOIN product_reviews reviews
    ON reviews.id = comments.review_id
SET comments.product_id = reviews.product_id;

-- 3. Make product association mandatory.
ALTER TABLE product_review_comments
    MODIFY COLUMN product_id BIGINT UNSIGNED NOT NULL;

-- 4. Remove the old review association.
ALTER TABLE product_review_comments
    DROP FOREIGN KEY fk_review_comments_review;

ALTER TABLE product_review_comments
    DROP INDEX idx_review_comments_timeline;

ALTER TABLE product_review_comments
    DROP COLUMN review_id;

-- 5. Add product-based discussion indexes.
ALTER TABLE product_review_comments
    ADD INDEX idx_discussion_comments_timeline (
        product_id,
        parent_comment_id,
        created_at,
        id
    ),
    ADD CONSTRAINT fk_discussion_comments_product
        FOREIGN KEY (product_id)
        REFERENCES products(id)
        ON DELETE RESTRICT;

-- Existing parent_comment_id and comment likes remain unchanged.
-- Review likes remain associated with product_reviews.

-- End of V18
