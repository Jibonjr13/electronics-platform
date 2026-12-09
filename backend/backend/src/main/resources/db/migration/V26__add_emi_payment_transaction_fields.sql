ALTER TABLE payment_transactions
    ADD COLUMN emi_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN emi_selected_installment SMALLINT UNSIGNED NULL,
    ADD COLUMN emi_max_inst_option SMALLINT UNSIGNED NULL,
    ADD COLUMN emi_allow_only BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN emi_instalment SMALLINT UNSIGNED NULL,
    ADD COLUMN emi_amount DECIMAL(12,2) NULL,
    ADD COLUMN emi_description VARCHAR(255) NULL,
    ADD COLUMN emi_issuer VARCHAR(150) NULL,
    ADD COLUMN card_issuer VARCHAR(150) NULL;

ALTER TABLE payment_transactions
    ADD CONSTRAINT chk_payment_transaction_emi_request
    CHECK (
        (
            emi_enabled = FALSE
            AND emi_selected_installment IS NULL
            AND emi_max_inst_option IS NULL
            AND emi_allow_only = FALSE
        )
        OR
        (
            emi_enabled = TRUE
            AND emi_selected_installment IS NOT NULL
            AND emi_selected_installment > 0
            AND emi_max_inst_option IS NOT NULL
            AND emi_max_inst_option >= emi_selected_installment
        )
    );
