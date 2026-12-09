
-- V2: Create Email Outbox Table

CREATE TABLE email_outbox (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,

    event_type VARCHAR(100) NOT NULL,
    recipient_email VARCHAR(255) NOT NULL,
    subject VARCHAR(255) NOT NULL,

    payload_ciphertext MEDIUMTEXT NOT NULL,
    encryption_key_version VARCHAR(50) NOT NULL,

    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',

    attempt_count INT UNSIGNED NOT NULL DEFAULT 0,
    max_attempts INT UNSIGNED NOT NULL DEFAULT 5,

    next_attempt_at DATETIME(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6),

    locked_at DATETIME(6),
    sent_at DATETIME(6),

    last_error VARCHAR(1000),

    created_at DATETIME(6) NOT NULL
        DEFAULT CURRENT_TIMESTAMP(6),

    CONSTRAINT chk_email_outbox_status
        CHECK (
            status IN (
                'PENDING',
                'PROCESSING',
                'SENT',
                'FAILED'
            )
        ),

    CONSTRAINT chk_email_outbox_attempts
        CHECK (attempt_count <= max_attempts),

    INDEX idx_email_outbox_pending (
        status,
        next_attempt_at,
        created_at
    )
) ENGINE=InnoDB;
