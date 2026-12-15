CREATE TABLE inventory.transfer_receipt
(
    id UUID NOT NULL,
    dispatch_id UUID NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    received_by UUID NOT NULL,
    received_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_transfer_receipt PRIMARY KEY (id),
    CONSTRAINT fk_receipt_dispatch FOREIGN KEY (dispatch_id) REFERENCES inventory.transfer_dispatch (id),
    CONSTRAINT uq_transfer_receipt_key UNIQUE (dispatch_id, idempotency_key),
    CONSTRAINT chk_transfer_receipt_hash CHECK (request_hash ~ '^[a-f0-9]{64}$')
);

CREATE TABLE inventory.transfer_receipt_item
(
    id UUID NOT NULL,
    receipt_id UUID NOT NULL,
    dispatch_item_id UUID NOT NULL,
    accepted_quantity BIGINT NOT NULL,
    damaged_quantity BIGINT NOT NULL,
    shortage_quantity BIGINT NOT NULL,
    reason VARCHAR(500),
    CONSTRAINT pk_transfer_receipt_item PRIMARY KEY (id),
    CONSTRAINT fk_receipt_line_receipt FOREIGN KEY (receipt_id) REFERENCES inventory.transfer_receipt (id),
    CONSTRAINT fk_receipt_line_dispatch_item FOREIGN KEY (dispatch_item_id) REFERENCES inventory.transfer_dispatch_item (id),
    CONSTRAINT uq_transfer_receipt_line UNIQUE (receipt_id, dispatch_item_id),
    CONSTRAINT chk_receipt_item_quantity CHECK (accepted_quantity >= 0 AND damaged_quantity >= 0 AND shortage_quantity >= 0
        AND (accepted_quantity > 0 OR damaged_quantity > 0 OR shortage_quantity > 0)),
    CONSTRAINT chk_receipt_item_reason CHECK ((damaged_quantity = 0 AND shortage_quantity = 0)
        OR (reason IS NOT NULL AND btrim(reason) <> ''))
);

CREATE TABLE inventory.transfer_discrepancy
(
    id UUID NOT NULL,
    receipt_item_id UUID NOT NULL,
    type VARCHAR(24) NOT NULL,
    quantity BIGINT NOT NULL,
    resolution VARCHAR(24),
    reason VARCHAR(500),
    resolved_by UUID,
    resolved_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT pk_transfer_discrepancy PRIMARY KEY (id),
    CONSTRAINT fk_discrepancy_receipt_item FOREIGN KEY (receipt_item_id) REFERENCES inventory.transfer_receipt_item (id),
    CONSTRAINT uq_transfer_discrepancy_type UNIQUE (receipt_item_id, type),
    CONSTRAINT chk_discrepancy_details CHECK (quantity > 0 AND type IN ('DAMAGED','SHORTAGE')),
    CONSTRAINT chk_discrepancy_resolution CHECK (
        (resolution IS NULL AND reason IS NULL AND resolved_by IS NULL AND resolved_at IS NULL)
        OR (resolution IS NOT NULL AND reason IS NOT NULL AND btrim(reason) <> ''
            AND resolved_by IS NOT NULL AND resolved_at IS NOT NULL
            AND ((type = 'DAMAGED' AND resolution = 'DISPOSED')
                OR (type = 'SHORTAGE' AND resolution IN ('LOST','REOPEN_TRANSIT'))))
    )
);

CREATE INDEX idx_receipt_item_dispatch_line ON inventory.transfer_receipt_item (dispatch_item_id);
