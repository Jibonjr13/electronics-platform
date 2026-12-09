
CREATE TABLE refund_investigations (
    id BIGINT NOT NULL AUTO_INCREMENT,

    payment_transaction_id BIGINT UNSIGNED NOT NULL,

    opened_by_user_id BIGINT UNSIGNED NOT NULL,

    assigned_to_user_id BIGINT UNSIGNED NULL,

    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',

    reason VARCHAR(500) NOT NULL,

    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6)
        ON UPDATE CURRENT_TIMESTAMP(6),

    closed_at DATETIME(6) NULL,

    PRIMARY KEY (id),

    CONSTRAINT uk_refund_investigation_transaction
        UNIQUE (payment_transaction_id),

    CONSTRAINT chk_refund_investigation_status
        CHECK (status IN ('OPEN', 'UNDER_REVIEW', 'CLOSED')),

    CONSTRAINT fk_refund_investigation_transaction
        FOREIGN KEY (payment_transaction_id)
        REFERENCES payment_transactions(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_refund_investigation_opened_by
        FOREIGN KEY (opened_by_user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_refund_investigation_assigned_to
        FOREIGN KEY (assigned_to_user_id)
        REFERENCES users(id)
        ON DELETE SET NULL,

    INDEX idx_refund_investigation_status (status, created_at)
);


CREATE TABLE refund_investigation_events (
    id BIGINT NOT NULL AUTO_INCREMENT,

    investigation_id BIGINT NOT NULL,

    actor_user_id BIGINT UNSIGNED NOT NULL,

    event_type VARCHAR(40) NOT NULL,

    note VARCHAR(1000) NULL,

    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),

    PRIMARY KEY (id),

    CONSTRAINT fk_refund_investigation_event_case
        FOREIGN KEY (investigation_id)
        REFERENCES refund_investigations(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_refund_investigation_event_actor
        FOREIGN KEY (actor_user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    INDEX idx_refund_investigation_events_case (
        investigation_id,
        created_at
    )
);
