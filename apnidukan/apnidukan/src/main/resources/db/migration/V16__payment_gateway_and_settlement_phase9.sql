ALTER TABLE payments
    ADD COLUMN payment_session_id VARCHAR(512) NULL AFTER gateway_order_id,
    ADD COLUMN gateway_charge_amount DECIMAL(12, 2) NOT NULL DEFAULT 0.00 AFTER amount,
    ADD COLUMN refund_amount DECIMAL(12, 2) NOT NULL DEFAULT 0.00 AFTER gateway_charge_amount,
    ADD COLUMN shopkeeper_payable_amount DECIMAL(12, 2) NOT NULL DEFAULT 0.00 AFTER refund_amount,
    ADD CONSTRAINT uk_payments_order UNIQUE (order_id),
    ADD CONSTRAINT chk_payment_accounting CHECK (
        gateway_charge_amount >= 0 AND refund_amount >= 0 AND shopkeeper_payable_amount >= 0
    );

ALTER TABLE payment_transactions
    ADD COLUMN notes VARCHAR(500) NULL AFTER gateway_reference,
    ADD CONSTRAINT uk_payment_transactions_gateway_id UNIQUE (gateway_transaction_id);

ALTER TABLE payment_settlements
    ADD COLUMN idempotency_key VARCHAR(180) NULL AFTER gateway_settlement_id,
    ADD CONSTRAINT uk_payment_settlements_idempotency UNIQUE (idempotency_key);

ALTER TABLE shopkeepers
    ADD COLUMN cashfree_vendor_id VARCHAR(120) NULL,
    ADD COLUMN cashfree_vendor_status VARCHAR(24) NULL,
    ADD CONSTRAINT uk_shopkeepers_cashfree_vendor UNIQUE (cashfree_vendor_id);

CREATE TABLE payment_webhook_events (
    id BIGINT NOT NULL AUTO_INCREMENT,
    gateway VARCHAR(32) NOT NULL,
    gateway_event_id VARCHAR(180) NOT NULL,
    payment_id BIGINT NULL,
    event_type VARCHAR(80) NOT NULL,
    processing_status VARCHAR(24) NOT NULL DEFAULT 'RECEIVED',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    received_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processed_at TIMESTAMP(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_payment_webhook_event UNIQUE (gateway, gateway_event_id),
    INDEX idx_payment_webhook_payment (payment_id, received_at),
    CONSTRAINT chk_payment_webhook_status CHECK (
        processing_status IN ('RECEIVED', 'PROCESSED', 'IGNORED', 'FAILED')
    ),
    CONSTRAINT fk_payment_webhook_payment FOREIGN KEY (payment_id) REFERENCES payments (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
