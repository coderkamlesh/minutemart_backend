CREATE TABLE customer.profile_image_attachment
(
    id UUID NOT NULL,
    account_id UUID NOT NULL,
    storage_object_id UUID NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    fingerprint VARCHAR(64) NOT NULL,
    state VARCHAR(32) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    retry_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_customer_profile_image_attachment PRIMARY KEY (id),
    CONSTRAINT uq_customer_profile_image_attachment_owner UNIQUE (id, account_id),
    CONSTRAINT uq_customer_profile_image_attachment_key UNIQUE (account_id, idempotency_key),
    CONSTRAINT uq_customer_profile_image_attachment_storage UNIQUE (storage_object_id),
    CONSTRAINT chk_customer_profile_image_attachment_state
        CHECK (state IN ('STAGED', 'PUBLISHED', 'DELETE_PENDING', 'DELETED'))
);
CREATE INDEX idx_customer_profile_image_attachment_retry
    ON customer.profile_image_attachment (state, retry_at);
CREATE UNIQUE INDEX uq_customer_profile_image_attachment_staged
    ON customer.profile_image_attachment (account_id) WHERE state = 'STAGED';
ALTER TABLE customer.customer ADD COLUMN profile_image_attachment_id UUID;
ALTER TABLE customer.customer ADD CONSTRAINT fk_customer_customer_profile_image
    FOREIGN KEY (profile_image_attachment_id, account_id)
        REFERENCES customer.profile_image_attachment (id, account_id);
ALTER TABLE customer.customer ADD CONSTRAINT chk_customer_customer_profile_image_source
    CHECK (profile_image_attachment_id IS NULL OR profile_image_url IS NULL);
