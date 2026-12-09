CREATE TABLE marketplace_user_presence (
 user_id BIGINT UNSIGNED NOT NULL,
 last_active_at DATETIME(6) NOT NULL,
 PRIMARY KEY(user_id),
 CONSTRAINT fk_marketplace_presence_user FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
CREATE TABLE marketplace_conversation_typing (
 conversation_id BIGINT UNSIGNED NOT NULL,
 user_id BIGINT UNSIGNED NOT NULL,
 updated_at DATETIME(6) NOT NULL,
 PRIMARY KEY(conversation_id,user_id),
 CONSTRAINT fk_marketplace_typing_conversation FOREIGN KEY(conversation_id) REFERENCES marketplace_conversations(id) ON DELETE CASCADE,
 CONSTRAINT fk_marketplace_typing_user FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
