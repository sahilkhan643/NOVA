CREATE TABLE media_assets (
    id BIGSERIAL PRIMARY KEY,
    asset_type VARCHAR(32) NOT NULL CHECK (asset_type IN (
        'CATEGORY_IMAGE', 'BRAND_LOGO', 'BEAUTY_BANNER', 'HOMEPAGE_PROMOTION',
        'REVIEW_IMAGE', 'PRIVATE_DOCUMENT'
    )),
    owner_key VARCHAR(120) NOT NULL,
    owner_user_id BIGINT REFERENCES users(id) ON DELETE CASCADE,
    storage_provider VARCHAR(24) NOT NULL,
    bucket_name VARCHAR(120) NOT NULL,
    object_key VARCHAR(300) NOT NULL,
    public_url VARCHAR(1200),
    content_type VARCHAR(100) NOT NULL,
    byte_size BIGINT NOT NULL CHECK (byte_size > 0),
    sha256 VARCHAR(64) NOT NULL,
    alt_text VARCHAR(180),
    title VARCHAR(180),
    target_url VARCHAR(1000),
    source_type VARCHAR(32),
    source_reference VARCHAR(500),
    rights_confirmed BOOLEAN NOT NULL DEFAULT FALSE,
    moderation_status VARCHAR(24) NOT NULL DEFAULT 'PENDING'
        CHECK (moderation_status IN ('PENDING', 'APPROVED', 'REJECTED', 'HIDDEN', 'ACTIVE')),
    sort_order INTEGER NOT NULL DEFAULT 0,
    created_by BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CHECK (
        (asset_type = 'PRIVATE_DOCUMENT' AND owner_user_id IS NOT NULL AND public_url IS NULL
            AND moderation_status = 'ACTIVE')
        OR
        (asset_type = 'REVIEW_IMAGE' AND owner_user_id IS NOT NULL AND public_url IS NOT NULL
            AND rights_confirmed = TRUE)
        OR
        (asset_type NOT IN ('PRIVATE_DOCUMENT', 'REVIEW_IMAGE') AND owner_user_id IS NULL
            AND public_url IS NOT NULL AND rights_confirmed = TRUE)
    )
);

CREATE INDEX ix_media_assets_owner_status
    ON media_assets (asset_type, owner_key, moderation_status, sort_order, id DESC);
CREATE INDEX ix_media_assets_review_user
    ON media_assets (owner_key, owner_user_id, id)
    WHERE asset_type = 'REVIEW_IMAGE';
CREATE INDEX ix_media_assets_private_owner
    ON media_assets (owner_user_id, created_at DESC)
    WHERE asset_type = 'PRIVATE_DOCUMENT';
CREATE INDEX ix_media_assets_object_key ON media_assets (object_key);

COMMENT ON TABLE media_assets IS
    'Metadata for managed public assets and user-owned private documents; object bytes live in configured media storage.';
