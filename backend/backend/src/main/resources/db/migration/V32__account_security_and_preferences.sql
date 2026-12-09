ALTER TABLE users
    ADD COLUMN username VARCHAR(40) NULL,
    ADD COLUMN avatar_url VARCHAR(500) NULL,
    ADD COLUMN theme_preference VARCHAR(10) NOT NULL DEFAULT 'SYSTEM',
    ADD COLUMN totp_secret_ciphertext VARCHAR(512) NULL,
    ADD COLUMN totp_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN pending_email VARCHAR(255) NULL;

UPDATE users SET username = CONCAT('user', id) WHERE username IS NULL;
ALTER TABLE users MODIFY COLUMN username VARCHAR(40) NOT NULL;
ALTER TABLE users ADD CONSTRAINT uk_users_username UNIQUE (username);

ALTER TABLE user_sessions
    ADD COLUMN device_label VARCHAR(160) NULL,
    ADD COLUMN user_agent VARCHAR(500) NULL,
    ADD COLUMN ip_address VARCHAR(45) NULL;

CREATE TABLE email_change_tokens (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id BIGINT UNSIGNED NOT NULL,
    pending_email VARCHAR(255) NOT NULL,
    token_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    used_at DATETIME(6) NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_email_change_token_hash UNIQUE (token_hash),
    CONSTRAINT fk_email_change_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT,
    INDEX idx_email_change_user_created (user_id, created_at)
) ENGINE=InnoDB;

CREATE TABLE account_deletion_requests (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id BIGINT UNSIGNED NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    requested_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    cancelled_at DATETIME(6) NULL,
    completed_at DATETIME(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT fk_account_deletion_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT,
    INDEX idx_account_deletion_status (status, requested_at)
) ENGINE=InnoDB;
