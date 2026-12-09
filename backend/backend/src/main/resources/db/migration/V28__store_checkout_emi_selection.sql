ALTER TABLE payments
    ADD COLUMN emi_offer_id BIGINT NULL,
    ADD COLUMN emi_selected_installment SMALLINT UNSIGNED NULL,
    ADD KEY idx_payments_emi_offer (emi_offer_id),
    ADD CONSTRAINT fk_payments_emi_offer
        FOREIGN KEY (emi_offer_id) REFERENCES emi_offers(id),
    ADD CONSTRAINT chk_payments_emi_selection CHECK (
        (emi_offer_id IS NULL AND emi_selected_installment IS NULL)
        OR
        (emi_offer_id IS NOT NULL AND emi_offer_id > 0
            AND emi_selected_installment IS NOT NULL
            AND emi_selected_installment > 0
            AND payment_method = 'ONLINE')
    );
