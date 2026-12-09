ALTER TABLE marketplace_listings
    ADD COLUMN latitude DECIMAL(10,7) NULL,
    ADD COLUMN longitude DECIMAL(10,7) NULL,
    ADD COLUMN expires_at DATETIME(6) NULL,
    ADD COLUMN renewed_at DATETIME(6) NULL;

CREATE TABLE marketplace_listing_images (
 id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
 listing_id BIGINT UNSIGNED NOT NULL,
 image_url VARCHAR(1000) NOT NULL,
 sort_order INT NOT NULL DEFAULT 0,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 PRIMARY KEY(id), KEY idx_marketplace_images_listing(listing_id,sort_order),
 CONSTRAINT fk_marketplace_images_listing FOREIGN KEY(listing_id) REFERENCES marketplace_listings(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE marketplace_user_activity (
 id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
 user_id BIGINT UNSIGNED NOT NULL,
 listing_id BIGINT UNSIGNED NULL,
 activity_type VARCHAR(24) NOT NULL,
 category_id BIGINT UNSIGNED NULL,
 search_term VARCHAR(160) NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 PRIMARY KEY(id), KEY idx_marketplace_activity_user(user_id,created_at), KEY idx_marketplace_activity_listing(listing_id),
 CONSTRAINT fk_marketplace_activity_user FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE,
 CONSTRAINT fk_marketplace_activity_listing FOREIGN KEY(listing_id) REFERENCES marketplace_listings(id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE marketplace_conversations (
 id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
 buyer_user_id BIGINT UNSIGNED NOT NULL,
 seller_user_id BIGINT UNSIGNED NOT NULL,
 listing_id BIGINT UNSIGNED NOT NULL,
 last_message_at DATETIME(6) NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 PRIMARY KEY(id), UNIQUE KEY uk_marketplace_conversation_pair_listing(buyer_user_id,seller_user_id,listing_id),
 KEY idx_marketplace_conversation_buyer(buyer_user_id,last_message_at), KEY idx_marketplace_conversation_seller(seller_user_id,last_message_at),
 CONSTRAINT fk_marketplace_conversation_buyer FOREIGN KEY(buyer_user_id) REFERENCES users(id) ON DELETE RESTRICT,
 CONSTRAINT fk_marketplace_conversation_seller FOREIGN KEY(seller_user_id) REFERENCES users(id) ON DELETE RESTRICT,
 CONSTRAINT fk_marketplace_conversation_listing FOREIGN KEY(listing_id) REFERENCES marketplace_listings(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE marketplace_messages (
 id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
 conversation_id BIGINT UNSIGNED NOT NULL,
 sender_user_id BIGINT UNSIGNED NOT NULL,
 message_type VARCHAR(12) NOT NULL DEFAULT 'TEXT',
 body TEXT NULL,
 attachment_url VARCHAR(1000) NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 read_at DATETIME(6) NULL,
 PRIMARY KEY(id), KEY idx_marketplace_messages_conversation(conversation_id,id), KEY idx_marketplace_messages_unread(conversation_id,read_at),
 CONSTRAINT fk_marketplace_message_conversation FOREIGN KEY(conversation_id) REFERENCES marketplace_conversations(id) ON DELETE CASCADE,
 CONSTRAINT fk_marketplace_message_sender FOREIGN KEY(sender_user_id) REFERENCES users(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE marketplace_user_blocks (
 blocker_user_id BIGINT UNSIGNED NOT NULL,
 blocked_user_id BIGINT UNSIGNED NOT NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 PRIMARY KEY(blocker_user_id,blocked_user_id),
 CONSTRAINT fk_marketplace_blocker FOREIGN KEY(blocker_user_id) REFERENCES users(id) ON DELETE CASCADE,
 CONSTRAINT fk_marketplace_blocked FOREIGN KEY(blocked_user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE marketplace_reviews (
 id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
 listing_id BIGINT UNSIGNED NOT NULL,
 reviewer_user_id BIGINT UNSIGNED NOT NULL,
 seller_user_id BIGINT UNSIGNED NOT NULL,
 rating TINYINT UNSIGNED NOT NULL,
 comment VARCHAR(2000) NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 PRIMARY KEY(id), UNIQUE KEY uk_marketplace_review_listing_reviewer(listing_id,reviewer_user_id),
 KEY idx_marketplace_reviews_seller(seller_user_id,created_at),
 CONSTRAINT fk_marketplace_review_listing FOREIGN KEY(listing_id) REFERENCES marketplace_listings(id) ON DELETE RESTRICT,
 CONSTRAINT fk_marketplace_review_reviewer FOREIGN KEY(reviewer_user_id) REFERENCES users(id) ON DELETE RESTRICT,
 CONSTRAINT fk_marketplace_review_seller FOREIGN KEY(seller_user_id) REFERENCES users(id) ON DELETE RESTRICT,
 CONSTRAINT chk_marketplace_review_rating CHECK(rating BETWEEN 1 AND 5)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE marketplace_reports (
 id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
 reporter_user_id BIGINT UNSIGNED NOT NULL,
 listing_id BIGINT UNSIGNED NULL,
 reported_user_id BIGINT UNSIGNED NULL,
 reason VARCHAR(80) NOT NULL,
 details VARCHAR(2000) NULL,
 status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
 reviewed_by_user_id BIGINT UNSIGNED NULL,
 reviewed_at DATETIME(6) NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 PRIMARY KEY(id), KEY idx_marketplace_reports_status(status,created_at),
 CONSTRAINT fk_marketplace_report_reporter FOREIGN KEY(reporter_user_id) REFERENCES users(id) ON DELETE RESTRICT,
 CONSTRAINT fk_marketplace_report_listing FOREIGN KEY(listing_id) REFERENCES marketplace_listings(id) ON DELETE RESTRICT,
 CONSTRAINT fk_marketplace_report_user FOREIGN KEY(reported_user_id) REFERENCES users(id) ON DELETE RESTRICT,
 CONSTRAINT fk_marketplace_report_reviewer FOREIGN KEY(reviewed_by_user_id) REFERENCES users(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE marketplace_moderation_history (
 id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
 admin_user_id BIGINT UNSIGNED NOT NULL,
 report_id BIGINT UNSIGNED NULL,
 listing_id BIGINT UNSIGNED NULL,
 target_user_id BIGINT UNSIGNED NULL,
 action VARCHAR(40) NOT NULL,
 notes VARCHAR(2000) NULL,
 created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
 PRIMARY KEY(id), KEY idx_marketplace_moderation_listing(listing_id,created_at), KEY idx_marketplace_moderation_user(target_user_id,created_at),
 CONSTRAINT fk_marketplace_moderation_admin FOREIGN KEY(admin_user_id) REFERENCES users(id) ON DELETE RESTRICT,
 CONSTRAINT fk_marketplace_moderation_report FOREIGN KEY(report_id) REFERENCES marketplace_reports(id) ON DELETE RESTRICT,
 CONSTRAINT fk_marketplace_moderation_listing FOREIGN KEY(listing_id) REFERENCES marketplace_listings(id) ON DELETE RESTRICT,
 CONSTRAINT fk_marketplace_moderation_user FOREIGN KEY(target_user_id) REFERENCES users(id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
