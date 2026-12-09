
-- =========================================================
-- V15: Admin User Management Audit Logs
-- =========================================================

CREATE TABLE admin_user_audit_logs (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,

    actor_user_id BIGINT UNSIGNED NOT NULL,
    target_user_id BIGINT UNSIGNED NOT NULL,

    action VARCHAR(40) NOT NULL,

    old_value VARCHAR(1000) DEFAULT NULL,
    new_value VARCHAR(1000) DEFAULT NULL,

    reason VARCHAR(1000) NOT NULL,

    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    INDEX idx_admin_user_audit_target_created (
        target_user_id,
        created_at,
        id
    ),

    INDEX idx_admin_user_audit_actor_created (
        actor_user_id,
        created_at,
        id
    ),

    INDEX idx_admin_user_audit_created (
        created_at,
        id
    ),

    CONSTRAINT fk_admin_user_audit_actor
        FOREIGN KEY (actor_user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_admin_user_audit_target
        FOREIGN KEY (target_user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT chk_admin_user_audit_different_users
        CHECK (actor_user_id <> target_user_id),

    CONSTRAINT chk_admin_user_audit_action
        CHECK (
            action IN (
                'ROLE_GRANTED',
                'ROLE_REVOKED',
                'ACCOUNT_STATUS_CHANGED'
            )
        ),

    CONSTRAINT chk_admin_user_audit_reason
        CHECK (CHAR_LENGTH(TRIM(reason)) > 0)

) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;
