ALTER TABLE users
    ADD COLUMN email_otp_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN sms_otp_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN phone_verified_at DATETIME(6) NULL;

CREATE TABLE account_otp_challenges (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id BIGINT UNSIGNED NOT NULL,
    channel VARCHAR(12) NOT NULL,
    purpose VARCHAR(12) NOT NULL,
    code_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    consumed_at DATETIME(6) NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT fk_account_otp_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_account_otp_user_channel (user_id, channel, created_at)
) ENGINE=InnoDB;
