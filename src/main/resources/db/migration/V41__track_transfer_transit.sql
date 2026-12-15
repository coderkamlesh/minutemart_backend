ALTER TABLE inventory.transfer_dispatch_item
    ADD COLUMN received_quantity BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN damaged_quantity BIGINT NOT NULL DEFAULT 0,
    ADD COLUMN shortage_quantity BIGINT NOT NULL DEFAULT 0,
    ADD CONSTRAINT chk_dispatch_item_balance CHECK (
        received_quantity BETWEEN 0 AND quantity
        AND damaged_quantity BETWEEN 0 AND received_quantity
        AND shortage_quantity BETWEEN 0 AND quantity - received_quantity
    );

CREATE INDEX idx_dispatch_in_transit ON inventory.transfer_dispatch_item (dispatch_id)
    WHERE received_quantity < quantity - shortage_quantity;
CREATE INDEX idx_dispatch_transfer_time ON inventory.transfer_dispatch (transfer_id, dispatched_at, id);
