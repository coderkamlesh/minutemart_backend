ALTER TABLE inventory.stock_movement
    DROP CONSTRAINT chk_stock_movement_type,
    ADD CONSTRAINT chk_stock_movement_type CHECK (
        (movement_type = 'PUTAWAY' AND reference_type = 'PUTAWAY_ITEM')
        OR (movement_type = 'TRANSFER_OUT' AND reference_type = 'TRANSFER_DISPATCH_ITEM')
        OR (movement_type = 'TRANSFER_IN' AND reference_type IN ('TRANSFER_RECEIPT_ITEM','TRANSFER_PUTAWAY_ITEM'))
        OR (movement_type IN ('ADJUSTMENT_IN','ADJUSTMENT_OUT','DAMAGE_OUT','EXPIRY_OUT','WASTAGE_OUT')
            AND reference_type = 'STOCK_ADJUSTMENT')
    );

CREATE TABLE inventory.stock_count (
    id UUID CONSTRAINT pk_stock_count PRIMARY KEY,
    stock_location_id UUID NOT NULL,
    status VARCHAR(24) NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    requested_by UUID NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_by UUID,
    reviewed_at TIMESTAMP WITH TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    bin_id UUID,
    started_at TIMESTAMP WITH TIME ZONE,
    submitted_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT fk_count_location FOREIGN KEY(stock_location_id) REFERENCES inventory.stock_location(id),
    CONSTRAINT uq_count_request UNIQUE(stock_location_id,idempotency_key),
    CONSTRAINT chk_count_status CHECK(status IN ('DRAFT','IN_PROGRESS','SUBMITTED','REJECTED','COMPLETED','CANCELLED')),
    CONSTRAINT chk_count_reviewer CHECK(reviewed_by <> requested_by)
);

CREATE TABLE inventory.stock_count_item (
    id UUID CONSTRAINT pk_stock_count_item PRIMARY KEY,
    stock_count_id UUID NOT NULL CONSTRAINT fk_count_item_count REFERENCES inventory.stock_count(id),
    stock_id UUID NOT NULL CONSTRAINT fk_count_balance REFERENCES inventory.stock(id),
    expected_quantity BIGINT NOT NULL,
    counted_quantity BIGINT,
    stock_version BIGINT NOT NULL,
    counted_by UUID,
    counted_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT uq_count_balance UNIQUE(stock_count_id,stock_id),
    CONSTRAINT chk_count_packs CHECK(expected_quantity >= 0 AND counted_quantity >= 0)
);

CREATE TABLE inventory.stock_count_history (
    id UUID CONSTRAINT pk_stock_count_history PRIMARY KEY,
    stock_count_id UUID NOT NULL CONSTRAINT fk_stock_count_history REFERENCES inventory.stock_count(id),
    version BIGINT NOT NULL,
    previous_status VARCHAR(24),
    new_status VARCHAR(24) NOT NULL,
    action VARCHAR(32) NOT NULL,
    reason VARCHAR(500),
    actor UUID NOT NULL,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_stock_count_history UNIQUE (stock_count_id,version)
);

CREATE TABLE inventory.stock_adjustment (
    id UUID CONSTRAINT pk_stock_adjustment PRIMARY KEY,
    stock_location_id UUID NOT NULL,
    status VARCHAR(24) NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    requested_by UUID NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_by UUID,
    reviewed_at TIMESTAMP WITH TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    stock_id UUID NOT NULL CONSTRAINT fk_adjustment_balance REFERENCES inventory.stock(id),
    stock_version BIGINT NOT NULL,
    count_item_id UUID CONSTRAINT fk_adjustment_count REFERENCES inventory.stock_count_item(id),
    quantity_delta BIGINT NOT NULL,
    reason_type VARCHAR(24) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    CONSTRAINT fk_adjustment_location FOREIGN KEY(stock_location_id) REFERENCES inventory.stock_location(id),
    CONSTRAINT uq_adjustment_count UNIQUE(count_item_id),
    CONSTRAINT uq_adjustment_request UNIQUE(stock_location_id,idempotency_key),
    CONSTRAINT chk_adjustment_delta CHECK(quantity_delta <> 0 AND (quantity_delta < 0 OR reason_type IN ('COUNT_VARIANCE','STOCK_CORRECTION'))),
    CONSTRAINT chk_adjustment_status CHECK(status IN ('PENDING_APPROVAL','APPROVED','REJECTED','CANCELLED')),
    CONSTRAINT chk_adjustment_reviewer CHECK(reviewed_by <> requested_by),
    CONSTRAINT chk_adjustment_reason CHECK(reason_type IN ('DAMAGE','EXPIRY','WASTAGE','COUNT_VARIANCE','STOCK_CORRECTION') AND length(trim(reason)) > 0)
);

CREATE TABLE inventory.stock_adjustment_history (
    id UUID CONSTRAINT pk_stock_adjustment_history PRIMARY KEY,
    stock_adjustment_id UUID NOT NULL CONSTRAINT fk_stock_adjustment_history REFERENCES inventory.stock_adjustment(id),
    version BIGINT NOT NULL,
    previous_status VARCHAR(24),
    new_status VARCHAR(24) NOT NULL,
    action VARCHAR(32) NOT NULL,
    reason VARCHAR(500),
    actor UUID NOT NULL,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_stock_adjustment_history UNIQUE (stock_adjustment_id,version)
);
