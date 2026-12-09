-- =========================================
-- V19: UPGRADE USER SESSION SECURITY
-- =========================================

-- 1. Add user token version
ALTER TABLE users
ADD COLUMN token_version INT UNSIGNED NOT NULL DEFAULT 0;


-- 2. Add session family and lifecycle fields
ALTER TABLE user_sessions
    ADD COLUMN family_id CHAR(36)
        CHARACTER SET ascii COLLATE ascii_bin DEFAULT NULL,

    ADD COLUMN absolute_expires_at DATETIME(6) DEFAULT NULL,

    ADD COLUMN last_used_at DATETIME(6) DEFAULT NULL,

    ADD COLUMN replaced_by_session_id BIGINT UNSIGNED DEFAULT NULL;


-- 3. Safely backfill existing sessions.
-- Each old session becomes its own family.
-- Existing expiry is preserved as its absolute expiry.
UPDATE user_sessions
SET
    family_id = UUID(),
    absolute_expires_at = expires_at,
    last_used_at = created_at;


-- 4. Enforce required fields
ALTER TABLE user_sessions
    MODIFY COLUMN family_id CHAR(36)
        CHARACTER SET ascii COLLATE ascii_bin NOT NULL,

    MODIFY COLUMN absolute_expires_at DATETIME(6) NOT NULL,

    MODIFY COLUMN last_used_at DATETIME(6) NOT NULL;


-- 5. Add indexes
ALTER TABLE user_sessions
    ADD INDEX idx_user_sessions_family (family_id),

    ADD INDEX idx_user_sessions_absolute_expiry (absolute_expires_at),

    ADD INDEX idx_user_sessions_family_active (
        family_id,
        revoked_at
    );


-- 6. Track replacement session
ALTER TABLE user_sessions
    ADD CONSTRAINT fk_user_sessions_replaced_by
        FOREIGN KEY (replaced_by_session_id)
        REFERENCES user_sessions(id)
        ON DELETE SET NULL;