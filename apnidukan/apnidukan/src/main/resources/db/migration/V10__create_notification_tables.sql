CREATE TABLE email_notification_logs (
    id BIGINT NOT NULL AUTO_INCREMENT,
    recipient_email VARCHAR(254) NOT NULL,
    notification_type VARCHAR(60) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    delivery_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    reference_type VARCHAR(40) NULL,
    reference_id BIGINT NULL,
    idempotency_key VARCHAR(180) NULL,
    error_message VARCHAR(1000) NULL,
    sent_at TIMESTAMP(6) NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_email_notifications_idempotency UNIQUE (idempotency_key),
    INDEX idx_email_notifications_status_created (delivery_status, created_at),
    INDEX idx_email_notifications_reference (reference_type, reference_id),
    CONSTRAINT chk_email_notifications_status CHECK (delivery_status IN ('PENDING', 'SENT', 'FAILED', 'RETRYING'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
