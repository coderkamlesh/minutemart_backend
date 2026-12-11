CREATE TABLE catalog.media_attachment
(
    id UUID NOT NULL,
    owner_type VARCHAR(16) NOT NULL,
    owner_id UUID NOT NULL,
    storage_object_id UUID NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    fingerprint VARCHAR(64) NOT NULL,
    state VARCHAR(32) NOT NULL,
    alt_text VARCHAR(255),
    display_order INTEGER NOT NULL DEFAULT 0,
    make_primary BOOLEAN NOT NULL DEFAULT FALSE,
    image_id UUID,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    retry_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_catalog_media_attachment PRIMARY KEY (id),
    CONSTRAINT uq_catalog_media_attachment_owner_identity UNIQUE (id, owner_id),
    CONSTRAINT uq_catalog_media_attachment_owner_key UNIQUE (owner_type, owner_id, idempotency_key),
    CONSTRAINT uq_catalog_media_attachment_storage UNIQUE (storage_object_id),
    CONSTRAINT chk_catalog_media_attachment_owner CHECK (owner_type IN ('SKU', 'CATEGORY', 'BRAND')),
    CONSTRAINT chk_catalog_media_attachment_state CHECK (state IN ('STAGED', 'PUBLISHED', 'DELETE_PENDING', 'DELETED')),
    CONSTRAINT chk_catalog_media_attachment_order CHECK (display_order >= 0)
);

CREATE INDEX idx_catalog_media_attachment_retry ON catalog.media_attachment (state, retry_at);
CREATE UNIQUE INDEX uq_catalog_media_attachment_staged_slot
    ON catalog.media_attachment (owner_type, owner_id)
    WHERE state = 'STAGED' AND owner_type <> 'SKU';

ALTER TABLE catalog.category ADD COLUMN media_attachment_id UUID;
ALTER TABLE catalog.brand ADD COLUMN media_attachment_id UUID;
ALTER TABLE catalog.sku_image ADD COLUMN media_attachment_id UUID;
ALTER TABLE catalog.sku_image ALTER COLUMN image_url DROP NOT NULL;
ALTER TABLE catalog.category ADD CONSTRAINT fk_catalog_category_media
    FOREIGN KEY (media_attachment_id, id) REFERENCES catalog.media_attachment (id, owner_id);
ALTER TABLE catalog.brand ADD CONSTRAINT fk_catalog_brand_media
    FOREIGN KEY (media_attachment_id, id) REFERENCES catalog.media_attachment (id, owner_id);
ALTER TABLE catalog.sku_image ADD CONSTRAINT fk_catalog_sku_image_media
    FOREIGN KEY (media_attachment_id, sku_id) REFERENCES catalog.media_attachment (id, owner_id);
ALTER TABLE catalog.category ADD CONSTRAINT chk_catalog_category_media_source
    CHECK (media_attachment_id IS NULL OR image_url IS NULL);
ALTER TABLE catalog.brand ADD CONSTRAINT chk_catalog_brand_media_source
    CHECK (media_attachment_id IS NULL OR logo_url IS NULL);
ALTER TABLE catalog.sku_image ADD CONSTRAINT chk_catalog_sku_image_media_source
    CHECK ((media_attachment_id IS NULL) <> (image_url IS NULL));
CREATE UNIQUE INDEX uq_catalog_sku_image_media ON catalog.sku_image (media_attachment_id)
    WHERE media_attachment_id IS NOT NULL;
