
-- =========================================================
-- V9: Add SSLCommerz Payment Risk Review Support
-- =========================================================

ALTER TABLE payments
    ADD COLUMN risk_review_required BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN risk_level TINYINT UNSIGNED NULL,
    ADD COLUMN risk_title VARCHAR(50) NULL,
    ADD COLUMN risk_reviewed_at DATETIME(6) NULL,
    ADD COLUMN risk_reviewed_by_user_id BIGINT UNSIGNED NULL,

    ADD CONSTRAINT chk_payments_risk_level
        CHECK (risk_level IS NULL OR risk_level IN (0, 1)),

    ADD CONSTRAINT fk_payments_risk_reviewed_by
        FOREIGN KEY (risk_reviewed_by_user_id)
        REFERENCES users(id)
        ON DELETE SET NULL,

    ADD INDEX idx_payments_risk_review
        (risk_review_required, status);
