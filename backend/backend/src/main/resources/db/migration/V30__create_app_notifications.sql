CREATE TABLE app_notifications (
    id BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    recipient_user_id BIGINT UNSIGNED NOT NULL,
    actor_user_id BIGINT UNSIGNED NULL,
    type VARCHAR(60) NOT NULL,
    title VARCHAR(180) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    target_url VARCHAR(500) NULL,
    dedupe_key VARCHAR(190) NULL,
    read_at DATETIME NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    CONSTRAINT fk_app_notification_recipient FOREIGN KEY (recipient_user_id) REFERENCES users(id),
    CONSTRAINT fk_app_notification_actor FOREIGN KEY (actor_user_id) REFERENCES users(id),
    CONSTRAINT uk_app_notification_dedupe UNIQUE (dedupe_key),
    INDEX idx_app_notifications_recipient_created (recipient_user_id, created_at),
    INDEX idx_app_notifications_recipient_read (recipient_user_id, read_at)
) ENGINE=InnoDB;
