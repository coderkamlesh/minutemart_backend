CREATE TABLE seller.seller_document
(
    id                  UUID                     NOT NULL,
    seller_id           UUID                     NOT NULL,
    document_type       VARCHAR(32)              NOT NULL,
    document_number     VARCHAR(80),
    storage_object_id   UUID                     NOT NULL,
    idempotency_key     VARCHAR(128)             NOT NULL,
    fingerprint         VARCHAR(64)              NOT NULL,
    state               VARCHAR(32)              NOT NULL,
    verification_status VARCHAR(16)              NOT NULL,
    reviewed_by         UUID,
    reviewed_at         TIMESTAMP WITH TIME ZONE,
    rejection_reason    VARCHAR(500),
    expires_at          TIMESTAMP WITH TIME ZONE,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    retry_at            TIMESTAMP WITH TIME ZONE,
    version             BIGINT                   NOT NULL,
    CONSTRAINT pk_seller_document PRIMARY KEY (id),
    CONSTRAINT fk_seller_document_seller FOREIGN KEY (seller_id) REFERENCES seller.seller (id),
    CONSTRAINT uq_seller_document_storage UNIQUE (storage_object_id),
    CONSTRAINT uq_seller_document_request UNIQUE (seller_id, document_type, idempotency_key),
    CONSTRAINT chk_seller_document_type CHECK (document_type IN (
        'PAN_CARD', 'GST_CERTIFICATE', 'FSSAI_LICENSE', 'BUSINESS_REGISTRATION', 'ADDRESS_PROOF', 'CANCELLED_CHEQUE')),
    CONSTRAINT chk_seller_document_state CHECK (state IN ('STAGED', 'ACTIVE', 'DELETE_PENDING', 'DELETED')),
    CONSTRAINT chk_seller_document_retry CHECK ((state IN ('STAGED', 'DELETE_PENDING')) = (retry_at IS NOT NULL)),
    CONSTRAINT chk_seller_document_review CHECK (
        (verification_status = 'PENDING' AND reviewed_by IS NULL AND reviewed_at IS NULL AND rejection_reason IS NULL)
        OR (verification_status = 'VERIFIED' AND reviewed_by IS NOT NULL AND reviewed_at IS NOT NULL AND rejection_reason IS NULL)
        OR (verification_status = 'REJECTED' AND reviewed_by IS NOT NULL AND reviewed_at IS NOT NULL
            AND rejection_reason IS NOT NULL AND btrim(rejection_reason) <> '')),
    CONSTRAINT chk_seller_document_version CHECK (version >= 0)
);

CREATE UNIQUE INDEX uq_seller_document_live_slot
    ON seller.seller_document (seller_id, document_type, state) WHERE state IN ('STAGED', 'ACTIVE');

CREATE INDEX idx_seller_document_retry ON seller.seller_document (retry_at) WHERE retry_at IS NOT NULL;
