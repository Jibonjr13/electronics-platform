CREATE TABLE marketplace_chat_images (
  filename VARCHAR(64) NOT NULL,
  conversation_id BIGINT UNSIGNED NOT NULL,
  uploader_user_id BIGINT UNSIGNED NOT NULL,
  content_type VARCHAR(30) NOT NULL,
  created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
  PRIMARY KEY (filename),
  KEY idx_marketplace_chat_images_conversation (conversation_id),
  KEY idx_marketplace_chat_images_created (created_at),
  CONSTRAINT fk_marketplace_chat_image_conversation FOREIGN KEY (conversation_id) REFERENCES marketplace_conversations(id) ON DELETE CASCADE,
  CONSTRAINT fk_marketplace_chat_image_user FOREIGN KEY (uploader_user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
