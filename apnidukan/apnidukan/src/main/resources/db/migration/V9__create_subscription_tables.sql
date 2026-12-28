CREATE TABLE subscription_plans (
    id BIGINT NOT NULL AUTO_INCREMENT,
    plan_code VARCHAR(32) NOT NULL,
    plan_name VARCHAR(100) NOT NULL,
    description VARCHAR(500) NULL,
    price DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    billing_period VARCHAR(16) NOT NULL DEFAULT 'MONTHLY',
    limits_config JSON NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_subscription_plans_code UNIQUE (plan_code),
    CONSTRAINT chk_subscription_plans_price CHECK (price >= 0),
    CONSTRAINT chk_subscription_plans_billing CHECK (billing_period IN ('MONTHLY', 'YEARLY', 'LIFETIME'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE subscriptions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    shopkeeper_id BIGINT NOT NULL,
    plan_id BIGINT NOT NULL,
    subscription_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    starts_at TIMESTAMP(6) NULL,
    expires_at TIMESTAMP(6) NULL,
    auto_renew BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_subscriptions_shopkeeper_status (shopkeeper_id, subscription_status),
    INDEX idx_subscriptions_expiry (expires_at, subscription_status),
    CONSTRAINT chk_subscriptions_status CHECK (subscription_status IN ('PENDING', 'ACTIVE', 'EXPIRED', 'CANCELLED')),
    CONSTRAINT fk_subscriptions_shopkeeper FOREIGN KEY (shopkeeper_id) REFERENCES shopkeepers (id) ON DELETE RESTRICT,
    CONSTRAINT fk_subscriptions_plan FOREIGN KEY (plan_id) REFERENCES subscription_plans (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
