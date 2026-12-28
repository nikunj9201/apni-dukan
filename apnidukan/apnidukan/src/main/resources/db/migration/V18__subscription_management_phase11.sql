ALTER TABLE subscriptions
    ADD COLUMN payment_status VARCHAR(24) NOT NULL DEFAULT 'NOT_REQUIRED',
    ADD CONSTRAINT chk_subscriptions_payment_status CHECK (
        payment_status IN ('NOT_REQUIRED', 'PENDING', 'PAID', 'FAILED', 'LATE_CAPTURE_REVIEW')
    );

CREATE TABLE subscription_payments (
    id BIGINT NOT NULL AUTO_INCREMENT,
    subscription_id BIGINT NOT NULL,
    gateway VARCHAR(32) NOT NULL,
    gateway_order_id VARCHAR(160) NULL,
    payment_session_id VARCHAR(512) NULL,
    amount DECIMAL(12, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    payment_status VARCHAR(24) NOT NULL,
    gateway_transaction_id VARCHAR(160) NULL,
    idempotency_key VARCHAR(180) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_subscription_payment_gateway_order UNIQUE (gateway_order_id),
    CONSTRAINT uk_subscription_payment_gateway_tx UNIQUE (gateway_transaction_id),
    CONSTRAINT uk_subscription_payment_idempotency UNIQUE (idempotency_key),
    INDEX idx_subscription_payment_sub_created (subscription_id, created_at),
    CONSTRAINT chk_subscription_payment_amount CHECK (amount >= 0),
    CONSTRAINT chk_subscription_payments_status CHECK (
        payment_status IN ('PENDING', 'CAPTURED', 'FAILED', 'LATE_CAPTURE_REVIEW', 'DUPLICATE_CAPTURE_REVIEW')
    ),
    CONSTRAINT fk_subscription_payment_subscription FOREIGN KEY (subscription_id)
        REFERENCES subscriptions (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE subscription_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    subscription_id BIGINT NOT NULL,
    changed_by_user_id BIGINT NULL,
    event_type VARCHAR(32) NOT NULL,
    subscription_status VARCHAR(20) NOT NULL,
    payment_status VARCHAR(24) NOT NULL,
    notes VARCHAR(500) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_subscription_history_sub_created (subscription_id, created_at),
    CONSTRAINT fk_subscription_history_subscription FOREIGN KEY (subscription_id)
        REFERENCES subscriptions (id) ON DELETE RESTRICT,
    CONSTRAINT fk_subscription_history_actor FOREIGN KEY (changed_by_user_id)
        REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE subscription_webhook_events (
    id BIGINT NOT NULL AUTO_INCREMENT,
    gateway_event_id VARCHAR(180) NOT NULL,
    subscription_payment_id BIGINT NULL,
    event_type VARCHAR(80) NOT NULL,
    processing_status VARCHAR(24) NOT NULL DEFAULT 'RECEIVED',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    processed_at TIMESTAMP(6) NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_subscription_webhook_event UNIQUE (gateway_event_id),
    INDEX idx_subscription_webhook_payment (subscription_payment_id, created_at),
    CONSTRAINT chk_subscription_webhook_status CHECK (
        processing_status IN ('RECEIVED', 'PROCESSED', 'IGNORED', 'FAILED')
    ),
    CONSTRAINT fk_subscription_webhook_payment FOREIGN KEY (subscription_payment_id)
        REFERENCES subscription_payments (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
