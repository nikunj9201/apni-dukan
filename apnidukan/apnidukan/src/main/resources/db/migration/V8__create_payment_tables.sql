CREATE TABLE payments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    gateway VARCHAR(32) NOT NULL,
    gateway_order_id VARCHAR(160) NULL,
    amount DECIMAL(12, 2) NOT NULL,
    currency CHAR(3) NOT NULL DEFAULT 'INR',
    payment_status VARCHAR(24) NOT NULL DEFAULT 'CREATED',
    idempotency_key VARCHAR(160) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_payments_order_created (order_id, created_at),
    CONSTRAINT uk_payments_idempotency UNIQUE (idempotency_key),
    CONSTRAINT uk_payments_gateway_order UNIQUE (gateway, gateway_order_id),
    CONSTRAINT chk_payments_amount CHECK (amount >= 0),
    CONSTRAINT chk_payments_gateway CHECK (gateway IN ('CASHFREE', 'RAZORPAY', 'CASH_ON_DELIVERY')),
    CONSTRAINT chk_payments_status CHECK (payment_status IN ('CREATED', 'PENDING', 'AUTHORIZED', 'CAPTURED', 'FAILED', 'CANCELLED', 'REFUND_PENDING', 'REFUNDED', 'PARTIALLY_REFUNDED')),
    CONSTRAINT fk_payments_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE payment_transactions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    payment_id BIGINT NOT NULL,
    gateway_transaction_id VARCHAR(160) NULL,
    transaction_type VARCHAR(24) NOT NULL,
    transaction_status VARCHAR(24) NOT NULL,
    amount DECIMAL(12, 2) NOT NULL,
    gateway_reference VARCHAR(255) NULL,
    response_payload JSON NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_payment_transactions_payment_created (payment_id, created_at),
    INDEX idx_payment_transactions_gateway_ref (gateway_transaction_id),
    CONSTRAINT chk_payment_transactions_amount CHECK (amount >= 0),
    CONSTRAINT fk_payment_transactions_payment FOREIGN KEY (payment_id) REFERENCES payments (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE payment_settlements (
    id BIGINT NOT NULL AUTO_INCREMENT,
    payment_id BIGINT NOT NULL,
    shopkeeper_id BIGINT NOT NULL,
    gateway_settlement_id VARCHAR(160) NULL,
    gross_amount DECIMAL(12, 2) NOT NULL,
    commission_amount DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    net_amount DECIMAL(12, 2) NOT NULL,
    settlement_status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    settled_at TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_payment_settlements_shopkeeper_status (shopkeeper_id, settlement_status),
    CONSTRAINT uk_payment_settlements_gateway_id UNIQUE (gateway_settlement_id),
    CONSTRAINT chk_payment_settlement_amounts CHECK (gross_amount >= 0 AND commission_amount >= 0 AND net_amount >= 0),
    CONSTRAINT fk_payment_settlements_payment FOREIGN KEY (payment_id) REFERENCES payments (id) ON DELETE RESTRICT,
    CONSTRAINT fk_payment_settlements_shopkeeper FOREIGN KEY (shopkeeper_id) REFERENCES shopkeepers (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE platform_commissions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    payment_id BIGINT NOT NULL,
    order_id BIGINT NOT NULL,
    commission_rate DECIMAL(7, 4) NOT NULL,
    eligible_amount DECIMAL(12, 2) NOT NULL,
    commission_amount DECIMAL(12, 2) NOT NULL,
    commission_status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_platform_commissions_payment UNIQUE (payment_id),
    INDEX idx_platform_commissions_order (order_id),
    CONSTRAINT chk_platform_commission_values CHECK (commission_rate >= 0 AND eligible_amount >= 0 AND commission_amount >= 0),
    CONSTRAINT fk_platform_commissions_payment FOREIGN KEY (payment_id) REFERENCES payments (id) ON DELETE RESTRICT,
    CONSTRAINT fk_platform_commissions_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
