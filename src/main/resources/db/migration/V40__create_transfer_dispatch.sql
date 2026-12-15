CREATE TABLE inventory.transfer_dispatch
(
    id UUID NOT NULL,
    transfer_id UUID NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    dispatched_by UUID NOT NULL,
    dispatched_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_transfer_dispatch PRIMARY KEY (id),
    CONSTRAINT fk_dispatch_transfer FOREIGN KEY (transfer_id) REFERENCES inventory.stock_transfer (id),
    CONSTRAINT uq_transfer_dispatch_key UNIQUE (transfer_id, idempotency_key),
    CONSTRAINT chk_transfer_dispatch_hash CHECK (request_hash ~ '^[a-f0-9]{64}$')
);

CREATE TABLE inventory.transfer_dispatch_item
(
    id UUID NOT NULL,
    dispatch_id UUID NOT NULL,
    allocation_id UUID NOT NULL,
    bin_id UUID NOT NULL,
    quantity BIGINT NOT NULL,
    volume_m3 NUMERIC(38, 15) NOT NULL,
    CONSTRAINT pk_transfer_dispatch_item PRIMARY KEY (id),
    CONSTRAINT fk_dispatch_line_dispatch FOREIGN KEY (dispatch_id) REFERENCES inventory.transfer_dispatch (id),
    CONSTRAINT fk_dispatch_line_allocation FOREIGN KEY (allocation_id) REFERENCES inventory.stock_transfer_allocation (id),
    CONSTRAINT uq_dispatch_allocation UNIQUE (allocation_id),
    CONSTRAINT chk_dispatch_line_quantity CHECK (quantity > 0 AND volume_m3 > 0)
);

CREATE INDEX idx_transfer_dispatch_item_dispatch ON inventory.transfer_dispatch_item (dispatch_id);
CREATE INDEX idx_transfer_dispatch_item_bin ON inventory.transfer_dispatch_item (bin_id);

ALTER TABLE warehouse.warehouse_bin
    ADD COLUMN released_volume_m3 NUMERIC(38, 15) NOT NULL DEFAULT 0,
    ADD CONSTRAINT chk_warehouse_bin_released_volume CHECK (released_volume_m3 >= 0);
