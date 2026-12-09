ALTER TABLE payment_transactions
ADD COLUMN refund_ref_id VARCHAR(100) NULL;

CREATE UNIQUE INDEX uk_payment_transactions_refund_ref_id
ON payment_transactions (refund_ref_id);