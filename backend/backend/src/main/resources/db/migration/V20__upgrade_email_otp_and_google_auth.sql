ALTER TABLE email_verification_tokens
    ADD COLUMN attempt_count INT NOT NULL DEFAULT 0
        AFTER used_at;

CREATE INDEX idx_email_verification_tokens_user_created
    ON email_verification_tokens (user_id, created_at DESC);

CREATE TABLE user_auth_providers (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    user_id BIGINT UNSIGNED NOT NULL,
    provider VARCHAR(30) NOT NULL,
    provider_subject VARCHAR(255) NOT NULL,
    provider_email VARCHAR(255) NOT NULL,
    linked_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    CONSTRAINT uk_auth_provider_subject
        UNIQUE (provider, provider_subject),

    CONSTRAINT uk_user_auth_provider
        UNIQUE (user_id, provider),

    CONSTRAINT fk_auth_provider_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    INDEX idx_auth_provider_user (user_id)
);

CREATE TABLE auth_rate_limits (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    identifier_hash CHAR(64)
        CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    attempt_count INT NOT NULL DEFAULT 0,
    window_started_at DATETIME(6) NOT NULL,
    locked_until DATETIME(6) NULL,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    CONSTRAINT uk_auth_rate_limit_identifier
        UNIQUE (identifier_hash),

    INDEX idx_auth_rate_limit_locked (locked_until)
);