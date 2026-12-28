ALTER TABLE product_images
    ADD COLUMN thumbnail_key VARCHAR(512) NULL AFTER image_url,
    ADD COLUMN medium_key VARCHAR(512) NULL AFTER thumbnail_key,
    ADD COLUMN content_type VARCHAR(100) NULL AFTER medium_key,
    ADD COLUMN file_size BIGINT NULL AFTER content_type,
    ADD COLUMN width INT NULL AFTER file_size,
    ADD COLUMN height INT NULL AFTER width;

ALTER TABLE shops
    ADD COLUMN logo_image_key VARCHAR(512) NULL,
    ADD COLUMN logo_thumbnail_key VARCHAR(512) NULL,
    ADD COLUMN logo_medium_key VARCHAR(512) NULL,
    ADD COLUMN logo_content_type VARCHAR(100) NULL,
    ADD COLUMN logo_file_size BIGINT NULL,
    ADD COLUMN logo_width INT NULL,
    ADD COLUMN logo_height INT NULL,
    ADD COLUMN cover_image_key VARCHAR(512) NULL,
    ADD COLUMN cover_thumbnail_key VARCHAR(512) NULL,
    ADD COLUMN cover_medium_key VARCHAR(512) NULL,
    ADD COLUMN cover_content_type VARCHAR(100) NULL,
    ADD COLUMN cover_file_size BIGINT NULL,
    ADD COLUMN cover_width INT NULL,
    ADD COLUMN cover_height INT NULL;
