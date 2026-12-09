CREATE TABLE marketplace_orders (
 id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
 buyer_user_id BIGINT UNSIGNED NOT NULL,
 seller_user_id BIGINT UNSIGNED NOT NULL,
 listing_id BIGINT UNSIGNED NOT NULL,
 price DECIMAL(12,2) NOT NULL,
 status VARCHAR(20) NOT NULL DEFAULT 'REQUESTED',
 buyer_note VARCHAR(1000) NULL,
 seller_note VARCHAR(1000) NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
 completed_at DATETIME(6) NULL,
 PRIMARY KEY(id), KEY idx_marketplace_orders_buyer(buyer_user_id,created_at), KEY idx_marketplace_orders_seller(seller_user_id,status,created_at),
 CONSTRAINT fk_marketplace_order_buyer FOREIGN KEY(buyer_user_id) REFERENCES users(id) ON DELETE RESTRICT,
 CONSTRAINT fk_marketplace_order_seller FOREIGN KEY(seller_user_id) REFERENCES users(id) ON DELETE RESTRICT,
 CONSTRAINT fk_marketplace_order_listing FOREIGN KEY(listing_id) REFERENCES marketplace_listings(id) ON DELETE RESTRICT,
 CONSTRAINT chk_marketplace_order_status CHECK(status IN ('REQUESTED','ACCEPTED','COMPLETED','CANCELLED','REJECTED'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
ALTER TABLE users ADD COLUMN marketplace_restricted BOOLEAN NOT NULL DEFAULT FALSE;
