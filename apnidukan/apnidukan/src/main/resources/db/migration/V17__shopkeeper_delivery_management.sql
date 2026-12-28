ALTER TABLE orders
    ADD COLUMN delivery_person_name VARCHAR(120) NULL,
    ADD COLUMN delivery_contact_phone VARCHAR(20) NULL,
    ADD COLUMN delivery_assigned_at DATETIME(6) NULL,
    ADD COLUMN estimated_delivery_at DATETIME(6) NULL,
    ADD COLUMN out_for_delivery_at DATETIME(6) NULL,
    ADD COLUMN delivered_at DATETIME(6) NULL,
    ADD COLUMN delivery_notes VARCHAR(1000) NULL,
    ADD INDEX idx_orders_shop_delivery_status (shop_id, order_status, created_at);

CREATE TABLE order_delivery_history (
    id BIGINT NOT NULL AUTO_INCREMENT,
    order_id BIGINT NOT NULL,
    changed_by_user_id BIGINT NULL,
    event_type VARCHAR(32) NOT NULL,
    delivery_person_name VARCHAR(120) NULL,
    delivery_contact_phone VARCHAR(20) NULL,
    notes VARCHAR(1000) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_order_delivery_history_order_created (order_id, created_at),
    CONSTRAINT fk_order_delivery_history_order FOREIGN KEY (order_id) REFERENCES orders (id) ON DELETE RESTRICT,
    CONSTRAINT fk_order_delivery_history_actor FOREIGN KEY (changed_by_user_id) REFERENCES users (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
