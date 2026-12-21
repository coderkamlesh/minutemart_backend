ALTER TABLE inventory.transfer_receipt_item
    ADD COLUMN allocated_quantity BIGINT NOT NULL DEFAULT 0,
    ADD CONSTRAINT chk_receipt_allocated CHECK (allocated_quantity BETWEEN 0 AND accepted_quantity);

ALTER TABLE inventory.stock_transfer_status_history
    DROP CONSTRAINT chk_transfer_history_action,
    ADD CONSTRAINT chk_transfer_history_action CHECK (action IN
        ('CREATED','ALLOCATED','DISPATCHED','RECEIVED','EXPIRED','RESOLVED','PUTAWAY'));

ALTER TABLE inventory.stock_movement
    DROP CONSTRAINT chk_stock_movement_type,
    ADD CONSTRAINT chk_stock_movement_type CHECK (
        (movement_type = 'PUTAWAY' AND reference_type = 'PUTAWAY_ITEM')
        OR (movement_type = 'TRANSFER_OUT' AND reference_type = 'TRANSFER_DISPATCH_ITEM')
        OR (movement_type = 'TRANSFER_IN' AND reference_type IN ('TRANSFER_RECEIPT_ITEM','TRANSFER_PUTAWAY_ITEM'))
    );

CREATE TABLE inventory.transfer_putaway (
    id UUID CONSTRAINT pk_transfer_putaway PRIMARY KEY,
    transfer_id UUID NOT NULL CONSTRAINT fk_putaway_transfer REFERENCES inventory.stock_transfer(id),
    receipt_id UUID NOT NULL CONSTRAINT fk_putaway_receipt REFERENCES inventory.transfer_receipt(id),
    idempotency_key VARCHAR(100) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    completed_by UUID NOT NULL,
    completed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_transfer_putaway_key UNIQUE (receipt_id, idempotency_key)
);

CREATE TABLE inventory.transfer_putaway_item (
    id UUID CONSTRAINT pk_transfer_putaway_item PRIMARY KEY,
    putaway_id UUID NOT NULL CONSTRAINT fk_placement_putaway REFERENCES inventory.transfer_putaway(id),
    line_number INTEGER NOT NULL,
    receipt_item_id UUID NOT NULL CONSTRAINT fk_placement_receipt_item REFERENCES inventory.transfer_receipt_item(id),
    bin_id UUID NOT NULL,
    quantity BIGINT NOT NULL,
    pack_volume_m3 NUMERIC(27,15) NOT NULL,
    CONSTRAINT uq_placement_line UNIQUE (putaway_id, line_number),
    CONSTRAINT uq_placement_bin UNIQUE (putaway_id, receipt_item_id, bin_id),
    CONSTRAINT chk_placement_positive CHECK (line_number > 0 AND quantity > 0 AND pack_volume_m3 > 0)
);
CREATE INDEX idx_placement_receipt ON inventory.transfer_putaway_item(receipt_item_id);
