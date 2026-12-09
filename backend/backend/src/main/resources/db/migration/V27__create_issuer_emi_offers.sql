CREATE TABLE emi_offers (
    id BIGINT NOT NULL AUTO_INCREMENT,
    issuer_code VARCHAR(40) NOT NULL,
    issuer_name VARCHAR(120) NOT NULL,
    offer_name VARCHAR(160) NOT NULL,
    minimum_amount DECIMAL(12,2) NOT NULL,
    interest_rate DECIMAL(5,2) NOT NULL DEFAULT 0.00,
    starts_at DATETIME NOT NULL,
    ends_at DATETIME NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    eligible_product_ids VARCHAR(2000) NULL,
    excluded_product_ids VARCHAR(2000) NULL,
    eligible_category_ids VARCHAR(2000) NULL,
    excluded_category_ids VARCHAR(2000) NULL,
    created_by BIGINT UNSIGNED NULL,
    updated_by BIGINT UNSIGNED NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id),
    UNIQUE KEY uk_emi_offers_issuer_name_dates (issuer_code, offer_name, starts_at),
    KEY idx_emi_offers_status_dates (status, starts_at, ends_at),
    CONSTRAINT fk_emi_offers_created_by FOREIGN KEY (created_by) REFERENCES users(id),
    CONSTRAINT fk_emi_offers_updated_by FOREIGN KEY (updated_by) REFERENCES users(id),
    CONSTRAINT chk_emi_offers_amount CHECK (minimum_amount > 0),
    CONSTRAINT chk_emi_offers_interest CHECK (interest_rate >= 0 AND interest_rate <= 100),
    CONSTRAINT chk_emi_offers_dates CHECK (starts_at < ends_at)
) ENGINE=InnoDB;

CREATE TABLE emi_offer_installments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    offer_id BIGINT NOT NULL,
    months SMALLINT UNSIGNED NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_emi_offer_installment (offer_id, months),
    CONSTRAINT fk_emi_installments_offer FOREIGN KEY (offer_id) REFERENCES emi_offers(id) ON DELETE CASCADE,
    CONSTRAINT chk_emi_installment_months CHECK (months > 0 AND months <= 36)
) ENGINE=InnoDB;

CREATE TABLE emi_offer_issuer_aliases (
    id BIGINT NOT NULL AUTO_INCREMENT,
    offer_id BIGINT NOT NULL,
    alias_value VARCHAR(100) NOT NULL,
    normalized_alias VARCHAR(100) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_emi_offer_alias (offer_id, normalized_alias),
    KEY idx_emi_offer_alias_normalized (normalized_alias),
    CONSTRAINT fk_emi_alias_offer FOREIGN KEY (offer_id) REFERENCES emi_offers(id) ON DELETE CASCADE
) ENGINE=InnoDB;

ALTER TABLE payment_transactions
    ADD COLUMN emi_offer_id BIGINT NULL,
    ADD COLUMN emi_issuer_code_snapshot VARCHAR(40) NULL,
    ADD COLUMN emi_issuer_name_snapshot VARCHAR(120) NULL,
    ADD COLUMN emi_offer_name_snapshot VARCHAR(160) NULL,
    ADD COLUMN emi_issuer_aliases_snapshot VARCHAR(1000) NULL,
    ADD KEY idx_payment_transactions_emi_offer (emi_offer_id),
    ADD CONSTRAINT fk_payment_transactions_emi_offer
        FOREIGN KEY (emi_offer_id) REFERENCES emi_offers(id);
