ALTER TABLE marketplace_messages
  ADD COLUMN edited_at DATETIME(6) NULL,
  ADD COLUMN deleted_at DATETIME(6) NULL,
  ADD COLUMN hidden_for_sender_at DATETIME(6) NULL,
  ADD COLUMN hidden_for_recipient_at DATETIME(6) NULL;

ALTER TABLE marketplace_conversations
  ADD COLUMN buyer_deleted_at DATETIME(6) NULL,
  ADD COLUMN seller_deleted_at DATETIME(6) NULL,
  ADD COLUMN buyer_muted BOOLEAN NOT NULL DEFAULT FALSE,
  ADD COLUMN seller_muted BOOLEAN NOT NULL DEFAULT FALSE;

CREATE TABLE marketplace_message_permissions (
  user_id BIGINT UNSIGNED NOT NULL,
  allow_messages BOOLEAN NOT NULL DEFAULT TRUE,
  updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
  PRIMARY KEY(user_id),
  CONSTRAINT fk_marketplace_message_permission_user FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
