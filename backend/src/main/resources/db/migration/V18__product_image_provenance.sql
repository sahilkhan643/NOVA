ALTER TABLE products ADD COLUMN image_source_type VARCHAR(32) NOT NULL DEFAULT 'UNVERIFIED';
ALTER TABLE products ADD COLUMN image_source_reference VARCHAR(500);
ALTER TABLE products ADD COLUMN image_is_verified BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE products ADD COLUMN image_is_illustrative BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE products ADD COLUMN image_usage_rights_confirmed BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE products ADD COLUMN image_uploaded_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL;
ALTER TABLE products ADD COLUMN image_uploaded_at TIMESTAMPTZ;
ALTER TABLE products ADD COLUMN image_status VARCHAR(16) NOT NULL DEFAULT 'NO_IMAGE';

UPDATE products SET image_source_type = 'PLACEHOLDER' WHERE image_url IS NULL;
UPDATE products SET image_status = 'ACTIVE' WHERE image_url IS NOT NULL;

ALTER TABLE products ADD CONSTRAINT chk_products_image_status CHECK (image_status IN ('NO_IMAGE', 'ACTIVE', 'HIDDEN'));
ALTER TABLE products ADD CONSTRAINT chk_products_image_source_type CHECK (image_source_type IN (
    'PLACEHOLDER', 'VERIFIED_PRODUCT', 'SELLER_PROVIDED', 'LICENSED_ILLUSTRATIVE', 'AI_ILLUSTRATIVE', 'UNVERIFIED'
));
