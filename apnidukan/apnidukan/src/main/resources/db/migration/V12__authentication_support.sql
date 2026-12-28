ALTER TABLE email_otps
    ADD COLUMN consumed_at TIMESTAMP(6) NULL AFTER verified_at,
    ADD INDEX idx_email_otps_user_purpose_consumed (user_id, purpose, consumed_at, created_at);

CREATE TABLE auth_rate_limit_buckets (
    id BIGINT NOT NULL AUTO_INCREMENT,
    bucket_key CHAR(64) NOT NULL,
    window_start TIMESTAMP(6) NOT NULL,
    request_count INT UNSIGNED NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_auth_rate_limit_bucket_window UNIQUE (bucket_key, window_start),
    INDEX idx_auth_rate_limit_window (window_start)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
