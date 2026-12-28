ALTER TABLE shops
    ADD COLUMN landmark VARCHAR(180) NULL AFTER area,
    ADD COLUMN rejection_reason VARCHAR(1000) NULL AFTER approval_status,
    ADD COLUMN reviewed_by_user_id BIGINT NULL AFTER rejection_reason,
    ADD COLUMN reviewed_at TIMESTAMP(6) NULL AFTER reviewed_by_user_id,
    ADD CONSTRAINT fk_shops_reviewer FOREIGN KEY (reviewed_by_user_id) REFERENCES users (id) ON DELETE SET NULL,
    ADD INDEX idx_shops_discovery (approval_status, shop_status, shop_category_id, city, pincode);

CREATE INDEX idx_shop_operating_hours_shop_day ON shop_operating_hours (shop_id, day_of_week);
