CREATE TABLE inventory.stock_transfer
(
    id UUID NOT NULL,
    transfer_number VARCHAR(40) NOT NULL,
    replenishment_request_id UUID NOT NULL,
    request_number VARCHAR(40) NOT NULL,
    request_version BIGINT NOT NULL,
    warehouse_id UUID NOT NULL,
    store_id UUID NOT NULL,
    source_location_id UUID NOT NULL,
    destination_location_id UUID NOT NULL,
    priority VARCHAR(16) NOT NULL,
    approved_by UUID NOT NULL,
    approved_at TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(24) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    dispatched_at TIMESTAMP WITH TIME ZONE,
    received_at TIMESTAMP WITH TIME ZONE,
    version BIGINT NOT NULL,
    CONSTRAINT pk_stock_transfer PRIMARY KEY (id),
    CONSTRAINT uq_stock_transfer_number UNIQUE (transfer_number),
    CONSTRAINT uq_stock_transfer_request UNIQUE (replenishment_request_id),
    CONSTRAINT fk_stock_transfer_source FOREIGN KEY (source_location_id) REFERENCES inventory.stock_location (id),
    CONSTRAINT fk_stock_transfer_destination FOREIGN KEY (destination_location_id) REFERENCES inventory.stock_location (id),
    CONSTRAINT chk_stock_transfer_locations CHECK (source_location_id <> destination_location_id),
    CONSTRAINT chk_stock_transfer_version CHECK (version >= 0 AND request_version >= 0),
    CONSTRAINT chk_stock_transfer_priority CHECK (priority IN ('NORMAL','HIGH','URGENT')),
    CONSTRAINT chk_stock_transfer_status CHECK (status IN ('PENDING', 'PARTIALLY_ALLOCATED', 'ALLOCATED', 'IN_TRANSIT', 'PARTIALLY_RECEIVED', 'DISCREPANCY', 'RECEIVED', 'CLOSED_WITH_LOSS'))
);

CREATE TABLE inventory.stock_transfer_item
(
    id UUID NOT NULL,
    transfer_id UUID NOT NULL,
    request_item_id UUID NOT NULL,
    line_number INTEGER NOT NULL,
    sku_id UUID NOT NULL,
    storage_type VARCHAR(16) NOT NULL,
    requested_quantity BIGINT NOT NULL,
    approved_quantity BIGINT NOT NULL,
    CONSTRAINT pk_stock_transfer_item PRIMARY KEY (id),
    CONSTRAINT fk_stock_transfer_item_transfer FOREIGN KEY (transfer_id) REFERENCES inventory.stock_transfer (id),
    CONSTRAINT uq_stock_transfer_item_request UNIQUE (request_item_id),
    CONSTRAINT uq_stock_transfer_item_sku UNIQUE (transfer_id, sku_id),
    CONSTRAINT uq_stock_transfer_item_line UNIQUE (transfer_id, line_number),
    CONSTRAINT chk_stock_transfer_item_quantity CHECK (approved_quantity > 0 AND approved_quantity <= requested_quantity),
    CONSTRAINT chk_stock_transfer_line CHECK (line_number BETWEEN 1 AND 500),
    CONSTRAINT chk_stock_transfer_storage CHECK (storage_type IN ('AMBIENT','DRY','CHILLED','FROZEN'))
);

CREATE TABLE inventory.stock_transfer_allocation
(
    id UUID NOT NULL,
    transfer_item_id UUID NOT NULL,
    stock_id UUID NOT NULL,
    quantity BIGINT NOT NULL,
    status VARCHAR(24) NOT NULL,
    allocated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_stock_transfer_allocation PRIMARY KEY (id),
    CONSTRAINT fk_transfer_alloc_item FOREIGN KEY (transfer_item_id) REFERENCES inventory.stock_transfer_item (id),
    CONSTRAINT fk_transfer_alloc_stock FOREIGN KEY (stock_id) REFERENCES inventory.stock (id),
    CONSTRAINT chk_transfer_alloc_quantity CHECK (quantity > 0),
    CONSTRAINT chk_transfer_alloc_status CHECK (status IN ('RESERVED', 'DISPATCHED', 'RELEASED'))
);

CREATE TABLE inventory.stock_transfer_status_history
(
    id UUID NOT NULL,
    transfer_id UUID NOT NULL,
    transfer_version BIGINT NOT NULL,
    action VARCHAR(24) NOT NULL,
    previous_status VARCHAR(24),
    new_status VARCHAR(24) NOT NULL,
    reference_id UUID NOT NULL,
    changed_by UUID,
    changed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_stock_transfer_status_history PRIMARY KEY (id),
    CONSTRAINT fk_transfer_history_transfer FOREIGN KEY (transfer_id) REFERENCES inventory.stock_transfer (id),
    CONSTRAINT uq_transfer_history_version UNIQUE (transfer_id, transfer_version),
    CONSTRAINT chk_transfer_history_actor CHECK ((action = 'EXPIRED') = (changed_by IS NULL)),
    CONSTRAINT chk_transfer_history_action CHECK (action IN ('CREATED', 'ALLOCATED', 'DISPATCHED', 'RECEIVED', 'EXPIRED', 'RESOLVED')),
    CONSTRAINT chk_transfer_history_status CHECK (new_status IN ('PENDING', 'PARTIALLY_ALLOCATED', 'ALLOCATED', 'IN_TRANSIT', 'PARTIALLY_RECEIVED', 'DISCREPANCY', 'RECEIVED', 'CLOSED_WITH_LOSS')
        AND (previous_status IS NULL OR previous_status IN ('PENDING', 'PARTIALLY_ALLOCATED', 'ALLOCATED', 'IN_TRANSIT', 'PARTIALLY_RECEIVED', 'DISCREPANCY', 'RECEIVED', 'CLOSED_WITH_LOSS')))
);

CREATE INDEX idx_transfer_source ON inventory.stock_transfer (warehouse_id, created_at DESC, id);
CREATE INDEX idx_transfer_destination ON inventory.stock_transfer (store_id, created_at DESC, id);
CREATE INDEX idx_transfer_alloc_item ON inventory.stock_transfer_allocation (transfer_item_id, status);
CREATE INDEX idx_transfer_alloc_stock ON inventory.stock_transfer_allocation (stock_id) WHERE status = 'RESERVED';
