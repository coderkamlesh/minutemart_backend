-- Storage module schema and tables

CREATE SCHEMA IF NOT EXISTS storage;

CREATE TABLE storage.storage_object
(
    id                  UUID                     NOT NULL,
    owner_module        VARCHAR(64)              NOT NULL,
    owner_type          VARCHAR(64)              NOT NULL,
    owner_id            UUID                     NOT NULL,
    object_key          VARCHAR(512)             NOT NULL,
    bucket              VARCHAR(255)             NOT NULL,
    content_type        VARCHAR(128)             NOT NULL,
    size_bytes          BIGINT,
    sha256              VARCHAR(64),
    status              VARCHAR(32)              NOT NULL DEFAULT 'PENDING',
    idempotency_key     VARCHAR(128)             NOT NULL,
    request_fingerprint VARCHAR(128)             NOT NULL,
    attempt_token       UUID,
    attempt_expires_at  TIMESTAMP WITH TIME ZONE,
    expires_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_storage_storage_object PRIMARY KEY (id),
    CONSTRAINT uq_storage_storage_object_object_key UNIQUE (object_key),
    CONSTRAINT uq_storage_storage_object_owner_idempotency
        UNIQUE (owner_module, owner_type, owner_id, idempotency_key),
    CONSTRAINT chk_storage_storage_object_status
        CHECK (status IN ('PENDING', 'READY', 'DELETE_PENDING', 'DELETED')),
    CONSTRAINT chk_storage_storage_object_size_bytes
        CHECK (size_bytes IS NULL OR size_bytes > 0),
    CONSTRAINT chk_storage_storage_object_sha256
        CHECK (sha256 IS NULL OR sha256 ~ '^[0-9a-f]{64}$'),
    CONSTRAINT chk_storage_storage_object_ready_fields
        CHECK (status <> 'READY' OR (size_bytes IS NOT NULL AND sha256 IS NOT NULL))
);

CREATE INDEX idx_storage_storage_object_status_expires_at
    ON storage.storage_object (status, expires_at);

CREATE INDEX idx_storage_storage_object_owner
    ON storage.storage_object (owner_module, owner_type, owner_id);

CREATE TABLE storage.retired_object_attempt
(
    id         UUID                     NOT NULL,
    object_id  UUID                     NOT NULL,
    bucket     VARCHAR(255)             NOT NULL,
    object_key VARCHAR(512)             NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    deleted_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT pk_storage_retired_object_attempt PRIMARY KEY (id),
    CONSTRAINT uq_storage_retired_object_attempt_object_key UNIQUE (object_key),
    CONSTRAINT fk_storage_retired_object_attempt_object FOREIGN KEY (object_id)
        REFERENCES storage.storage_object (id) ON DELETE CASCADE
);

CREATE INDEX idx_storage_retired_object_attempt_deleted_at
    ON storage.retired_object_attempt (deleted_at, created_at);
