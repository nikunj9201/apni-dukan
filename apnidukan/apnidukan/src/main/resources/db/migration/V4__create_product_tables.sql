CREATE TABLE product_categories (
    id BIGINT NOT NULL AUTO_INCREMENT,
    parent_category_id BIGINT NULL,
    name VARCHAR(120) NOT NULL,
    description VARCHAR(500) NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_product_categories_name_parent UNIQUE (parent_category_id, name),
    INDEX idx_product_categories_parent (parent_category_id),
    CONSTRAINT fk_product_categories_parent FOREIGN KEY (parent_category_id) REFERENCES product_categories (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE products (
    id BIGINT NOT NULL AUTO_INCREMENT,
    shop_id BIGINT NOT NULL,
    category_id BIGINT NOT NULL,
    product_name VARCHAR(200) NOT NULL,
    description TEXT NULL,
    brand VARCHAR(120) NULL,
    sku VARCHAR(80) NOT NULL,
    barcode VARCHAR(80) NULL,
    mrp DECIMAL(12, 2) NOT NULL,
    selling_price DECIMAL(12, 2) NOT NULL,
    stock_quantity INT UNSIGNED NOT NULL DEFAULT 0,
    minimum_stock_level INT UNSIGNED NOT NULL DEFAULT 5,
    unit VARCHAR(32) NOT NULL,
    product_status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    expiry_date DATE NULL,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    CONSTRAINT uk_products_shop_sku UNIQUE (shop_id, sku),
    CONSTRAINT uk_products_shop_barcode UNIQUE (shop_id, barcode),
    INDEX idx_products_shop_status (shop_id, product_status),
    INDEX idx_products_category_status (category_id, product_status),
    INDEX idx_products_name (product_name),
    CONSTRAINT chk_products_prices CHECK (mrp >= 0 AND selling_price >= 0 AND selling_price <= mrp),
    CONSTRAINT chk_products_status CHECK (product_status IN ('ACTIVE', 'INACTIVE', 'OUT_OF_STOCK', 'DISCONTINUED')),
    CONSTRAINT fk_products_shop FOREIGN KEY (shop_id) REFERENCES shops (id) ON DELETE RESTRICT,
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES product_categories (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE product_images (
    id BIGINT NOT NULL AUTO_INCREMENT,
    product_id BIGINT NOT NULL,
    image_key VARCHAR(512) NOT NULL,
    image_url VARCHAR(1024) NULL,
    display_order SMALLINT UNSIGNED NOT NULL DEFAULT 0,
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    INDEX idx_product_images_product (product_id, display_order),
    CONSTRAINT fk_product_images_product FOREIGN KEY (product_id) REFERENCES products (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
