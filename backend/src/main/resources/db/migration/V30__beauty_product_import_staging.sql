CREATE TABLE beauty_import_batches (
    id BIGSERIAL PRIMARY KEY,
    source_reference VARCHAR(500) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'COMPLETED', 'CANCELLED')),
    created_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    completed_at TIMESTAMPTZ
);

CREATE TABLE beauty_import_items (
    id BIGSERIAL PRIMARY KEY,
    batch_id BIGINT NOT NULL REFERENCES beauty_import_batches(id) ON DELETE CASCADE,
    slug VARCHAR(180) NOT NULL,
    name VARCHAR(180) NOT NULL,
    brand VARCHAR(120) NOT NULL,
    category_slug VARCHAR(120) NOT NULL,
    description TEXT NOT NULL,
    feature_summary VARCHAR(500),
    external_product_url VARCHAR(1000),
    external_image_url VARCHAR(1000),
    proposed_price NUMERIC(12, 2),
    proposed_currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    proposed_stock_quantity INTEGER,
    verified_price NUMERIC(12, 2),
    verified_currency VARCHAR(3),
    verified_stock_quantity INTEGER,
    price_source_reference VARCHAR(500),
    stock_source_reference VARCHAR(500),
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING', 'IMPORTED', 'REJECTED')),
    imported_product_id BIGINT REFERENCES products(id) ON DELETE SET NULL,
    reviewed_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    reviewed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE (batch_id, slug),
    CHECK (proposed_price IS NULL OR proposed_price > 0),
    CHECK (proposed_stock_quantity IS NULL OR proposed_stock_quantity >= 0),
    CHECK (verified_price IS NULL OR verified_price > 0),
    CHECK (verified_stock_quantity IS NULL OR verified_stock_quantity >= 0)
);

CREATE INDEX ix_beauty_import_batches_status_created
    ON beauty_import_batches (status, created_at DESC);
CREATE INDEX ix_beauty_import_items_batch_status
    ON beauty_import_items (batch_id, status, id);

COMMENT ON TABLE beauty_import_items IS
    'Beauty import proposals stay isolated until an admin approves current price and stock with source references. External media URLs are stored for review and never copied automatically.';
