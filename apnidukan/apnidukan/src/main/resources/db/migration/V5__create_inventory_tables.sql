CREATE TABLE inventory_transactions (
    id BIGINT NOT NULL AUTO_INCREMENT,
    product_id BIGINT NOT NULL,
    transaction_type VARCHAR(20) NOT NULL,
    quantity INT UNSIGNED NOT NULL,
    previous_stock INT UNSIGNED NOT NULL,
    new_stock INT UNSIGNED NOT NULL,
    reference_type VARCHAR(40) NULL,
    reference_id BIGINT NULL,
    remarks VARCHAR(500) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_inventory_product_created (product_id, created_at),
    INDEX idx_inventory_reference (reference_type, reference_id),
    CONSTRAINT chk_inventory_transaction_type CHECK (transaction_type IN ('STOCK_IN', 'STOCK_OUT', 'SALE', 'RETURN', 'ADJUSTMENT')),
    CONSTRAINT chk_inventory_quantity CHECK (quantity > 0),
    CONSTRAINT fk_inventory_transactions_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE stock_alert_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    product_id BIGINT NOT NULL,
    shop_id BIGINT NOT NULL,
    alert_type VARCHAR(20) NOT NULL,
    previous_stock INT UNSIGNED NOT NULL,
    current_stock INT UNSIGNED NOT NULL,
    event_key VARCHAR(160) NULL,
    email_sent BOOLEAN NOT NULL DEFAULT FALSE,
    sent_at TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_stock_alert_event_key UNIQUE (event_key),
    INDEX idx_stock_alert_product_type (product_id, alert_type, created_at),
    INDEX idx_stock_alert_shop_created (shop_id, created_at),
    CONSTRAINT chk_stock_alert_type CHECK (alert_type IN ('LOW_STOCK', 'CRITICAL_STOCK', 'OUT_OF_STOCK')),
    CONSTRAINT fk_stock_alert_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE RESTRICT,
    CONSTRAINT fk_stock_alert_shop FOREIGN KEY (shop_id) REFERENCES shops (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
