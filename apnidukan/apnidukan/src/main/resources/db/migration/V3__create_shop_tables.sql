CREATE TABLE shop_categories (
    id BIGINT NOT NULL AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(500) NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_shop_categories_name UNIQUE (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE shopkeepers (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    business_name VARCHAR(180) NULL,
    verification_status VARCHAR(24) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_shopkeepers_user UNIQUE (user_id),
    CONSTRAINT chk_shopkeepers_verification CHECK (verification_status IN ('PENDING', 'VERIFIED', 'REJECTED')),
    CONSTRAINT fk_shopkeepers_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE shops (
    id BIGINT NOT NULL AUTO_INCREMENT,
    shopkeeper_id BIGINT NOT NULL,
    shop_category_id BIGINT NOT NULL,
    shop_name VARCHAR(180) NOT NULL,
    description TEXT NULL,
    contact_number VARCHAR(20) NOT NULL,
    email VARCHAR(254) NULL,
    address VARCHAR(255) NOT NULL,
    area VARCHAR(180) NOT NULL,
    city VARCHAR(120) NOT NULL,
    state VARCHAR(120) NOT NULL,
    pincode VARCHAR(10) NOT NULL,
    latitude DECIMAL(10, 7) NOT NULL,
    longitude DECIMAL(10, 7) NOT NULL,
    delivery_radius_km DECIMAL(6, 2) NOT NULL DEFAULT 5.00,
    minimum_order_amount DECIMAL(12, 2) NOT NULL DEFAULT 0.00,
    estimated_delivery_minutes SMALLINT UNSIGNED NOT NULL DEFAULT 45,
    opening_time TIME NULL,
    closing_time TIME NULL,
    shop_status VARCHAR(16) NOT NULL DEFAULT 'CLOSED',
    approval_status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_shops_owner_status (shopkeeper_id, approval_status, shop_status),
    INDEX idx_shops_city_category (city, shop_category_id),
    INDEX idx_shops_location (latitude, longitude),
    CONSTRAINT chk_shops_latitude CHECK (latitude BETWEEN -90 AND 90),
    CONSTRAINT chk_shops_longitude CHECK (longitude BETWEEN -180 AND 180),
    CONSTRAINT chk_shops_radius CHECK (delivery_radius_km > 0),
    CONSTRAINT chk_shops_minimum_order CHECK (minimum_order_amount >= 0),
    CONSTRAINT chk_shops_status CHECK (shop_status IN ('OPEN', 'CLOSED', 'BUSY')),
    CONSTRAINT chk_shops_approval CHECK (approval_status IN ('PENDING', 'APPROVED', 'REJECTED', 'SUSPENDED')),
    CONSTRAINT fk_shops_shopkeeper FOREIGN KEY (shopkeeper_id) REFERENCES shopkeepers (id) ON DELETE RESTRICT,
    CONSTRAINT fk_shops_category FOREIGN KEY (shop_category_id) REFERENCES shop_categories (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE shop_operating_hours (
    id BIGINT NOT NULL AUTO_INCREMENT,
    shop_id BIGINT NOT NULL,
    day_of_week TINYINT UNSIGNED NOT NULL,
    opening_time TIME NULL,
    closing_time TIME NULL,
    closed BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_shop_operating_hours_day UNIQUE (shop_id, day_of_week),
    CONSTRAINT chk_shop_operating_hours_day CHECK (day_of_week BETWEEN 1 AND 7),
    CONSTRAINT fk_shop_operating_hours_shop FOREIGN KEY (shop_id) REFERENCES shops (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
