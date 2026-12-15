CREATE TABLE store.replenishment_request
(
    id UUID NOT NULL,
    request_number VARCHAR(40) NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    store_id UUID NOT NULL,
    warehouse_id UUID NOT NULL,
    status VARCHAR(24) NOT NULL,
    priority VARCHAR(16) NOT NULL,
    requested_by UUID NOT NULL,
    requested_at TIMESTAMP WITH TIME ZONE NOT NULL,
    submitted_at TIMESTAMP WITH TIME ZONE,
    reviewed_by UUID,
    reviewed_at TIMESTAMP WITH TIME ZONE,
    review_reason VARCHAR(500),
    updated_by UUID NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL,
    CONSTRAINT pk_replenishment_request PRIMARY KEY (id),
    CONSTRAINT fk_replenishment_request_store FOREIGN KEY (store_id) REFERENCES store.dark_store (id),
    CONSTRAINT uq_replenishment_request_number UNIQUE (request_number),
    CONSTRAINT uq_replenishment_request_key UNIQUE (store_id, idempotency_key),
    CONSTRAINT chk_replenishment_request_key CHECK (idempotency_key ~ '^[A-Za-z0-9._:-]+$'
        AND request_hash ~ '^[a-f0-9]{64}$'),
    CONSTRAINT chk_replenishment_request_priority CHECK (priority IN ('NORMAL', 'HIGH', 'URGENT')),
    CONSTRAINT chk_replenishment_request_version CHECK (version >= 0),
    CONSTRAINT chk_replenishment_request_status CHECK (
        (status = 'DRAFT' AND submitted_at IS NULL)
        OR (status IN ('SUBMITTED', 'APPROVED', 'PARTIALLY_APPROVED', 'REJECTED') AND submitted_at IS NOT NULL)
        OR status = 'CANCELLED'
    ),
    CONSTRAINT chk_replenishment_request_review CHECK (
        (status IN ('DRAFT', 'SUBMITTED', 'CANCELLED') AND reviewed_at IS NULL
            AND reviewed_by IS NULL AND review_reason IS NULL)
        OR (status IN ('APPROVED', 'PARTIALLY_APPROVED', 'REJECTED')
            AND reviewed_at IS NOT NULL AND reviewed_by IS NOT NULL)
    )
);

CREATE INDEX idx_replenishment_store_requests
    ON store.replenishment_request (store_id, requested_at DESC, id);
CREATE INDEX idx_replenishment_warehouse_queue
    ON store.replenishment_request (warehouse_id, status, submitted_at, id);

CREATE TABLE store.replenishment_request_item
(
    id UUID NOT NULL,
    request_id UUID NOT NULL,
    line_number INTEGER NOT NULL,
    sku_id UUID NOT NULL,
    sku_code VARCHAR(64) NOT NULL,
    sku_name VARCHAR(200) NOT NULL,
    storage_type VARCHAR(16) NOT NULL,
    requested_quantity BIGINT NOT NULL,
    approved_quantity BIGINT,
    decision_reason VARCHAR(500),
    CONSTRAINT pk_replenishment_request_item PRIMARY KEY (id),
    CONSTRAINT fk_replenishment_item_request FOREIGN KEY (request_id) REFERENCES store.replenishment_request (id),
    CONSTRAINT uq_replenishment_item_sku UNIQUE (request_id, sku_id),
    CONSTRAINT uq_replenishment_item_line UNIQUE (request_id, line_number),
    CONSTRAINT chk_replenishment_item_line CHECK (line_number BETWEEN 1 AND 500),
    CONSTRAINT chk_replenishment_item_storage CHECK (storage_type IN ('AMBIENT', 'CHILLED', 'FROZEN', 'DRY')),
    CONSTRAINT chk_replenishment_item_quantity CHECK (
        requested_quantity > 0 AND (approved_quantity IS NULL OR approved_quantity BETWEEN 0 AND requested_quantity)
    ),
    CONSTRAINT chk_replenishment_item_reason CHECK (
        (approved_quantity IS NULL AND decision_reason IS NULL)
        OR (approved_quantity IS NOT NULL AND (approved_quantity = requested_quantity
            OR (decision_reason IS NOT NULL AND btrim(decision_reason) <> '')))
    )
);

CREATE TABLE store.replenishment_request_status_history
(
    id UUID NOT NULL,
    request_id UUID NOT NULL,
    request_version BIGINT NOT NULL,
    previous_status VARCHAR(24),
    new_status VARCHAR(24) NOT NULL,
    reason VARCHAR(500),
    changed_by UUID NOT NULL,
    changed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_replenishment_request_history PRIMARY KEY (id),
    CONSTRAINT fk_replenishment_history_request FOREIGN KEY (request_id) REFERENCES store.replenishment_request (id),
    CONSTRAINT uq_replenishment_history_version UNIQUE (request_id, request_version),
    CONSTRAINT chk_replenishment_history_transition CHECK (
        (request_version = 0 AND previous_status IS NULL AND new_status = 'DRAFT')
        OR (request_version > 0 AND previous_status IS NOT NULL AND (
            (previous_status = 'DRAFT' AND new_status IN ('SUBMITTED', 'CANCELLED'))
            OR (previous_status = 'SUBMITTED' AND new_status IN ('APPROVED', 'PARTIALLY_APPROVED', 'REJECTED', 'CANCELLED'))
        ))
    ),
    CONSTRAINT chk_replenishment_cancel_reason CHECK (
        new_status <> 'CANCELLED' OR (reason IS NOT NULL AND btrim(reason) <> '')
    )
);
