ALTER TABLE inventory.stock_reservation
    DROP CONSTRAINT chk_reservation_status,
    ADD COLUMN consumed_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN consumed_by UUID,
    ADD COLUMN pick_task_id UUID,
    ADD COLUMN removal_operation_id UUID,
    ADD CONSTRAINT uq_reservation_pick_task UNIQUE (pick_task_id),
    ADD CONSTRAINT chk_reservation_status CHECK (
        status IN ('ACTIVE','CONFIRMED','RELEASED','EXPIRED','CONSUMED')
        AND (status IN ('RELEASED','EXPIRED')) = (released_at IS NOT NULL)
        AND (status NOT IN ('CONFIRMED','CONSUMED') OR confirmed_at IS NOT NULL)
        AND (status = 'CONSUMED') = (consumed_at IS NOT NULL)
        AND (status = 'CONSUMED') = (consumed_by IS NOT NULL)
        AND (status = 'CONSUMED') = (pick_task_id IS NOT NULL)
        AND (status = 'CONSUMED') = (removal_operation_id IS NOT NULL));

ALTER TABLE inventory.stock_reservation_history
    DROP CONSTRAINT chk_hold_action,
    ADD CONSTRAINT chk_hold_action CHECK (action IN ('ACTIVE','CONFIRMED','RELEASED','EXPIRED','CONSUMED'));

ALTER TABLE inventory.stock_movement
    DROP CONSTRAINT chk_stock_movement_type,
    ADD CONSTRAINT chk_stock_movement_type CHECK (
        (movement_type = 'PUTAWAY' AND reference_type = 'PUTAWAY_ITEM')
        OR (movement_type = 'TRANSFER_OUT' AND reference_type = 'TRANSFER_DISPATCH_ITEM')
        OR (movement_type = 'TRANSFER_IN' AND reference_type IN ('TRANSFER_RECEIPT_ITEM','TRANSFER_PUTAWAY_ITEM'))
        OR (movement_type IN ('ADJUSTMENT_IN','ADJUSTMENT_OUT','DAMAGE_OUT','EXPIRY_OUT','WASTAGE_OUT')
            AND reference_type = 'STOCK_ADJUSTMENT')
        OR (movement_type = 'ORDER_OUT' AND reference_type = 'ORDER_ALLOCATION'));

ALTER TABLE fulfillment.pick_task
    DROP CONSTRAINT chk_pick_task_state,
    ADD COLUMN removal_operation_id UUID,
    ADD COLUMN removal_role VARCHAR(32),
    ADD COLUMN removed_at TIMESTAMP WITH TIME ZONE,
    ADD CONSTRAINT chk_pick_task_removal CHECK (
        (status = 'REMOVED') = (removed_at IS NOT NULL)
        AND (removal_operation_id IS NULL) = (removal_role IS NULL)
        AND (removal_role IS NULL OR removal_role = 'STORE_STAFF')
        AND (removal_operation_id IS NULL OR status IN ('POSTING','REMOVED','REVIEW_REQUIRED'))),
    ADD CONSTRAINT chk_pick_task_state CHECK (
        (status = 'READY' AND assigned_account_id IS NULL AND claimed_at IS NULL AND next_attempt_at IS NULL)
        OR (status = 'CLAIMING' AND assigned_account_id IS NOT NULL AND claimed_at IS NULL AND next_attempt_at IS NOT NULL)
        OR (status IN ('CLAIMED','SCANNED','POSTING','REMOVED') AND assigned_account_id IS NOT NULL
            AND claimed_at IS NOT NULL AND (status = 'POSTING') = (next_attempt_at IS NOT NULL)
            AND (status NOT IN ('POSTING','REMOVED') OR removal_operation_id IS NOT NULL))
        OR (status = 'REVIEW_REQUIRED' AND next_attempt_at IS NULL));

CREATE INDEX idx_pick_task_posting ON fulfillment.pick_task (next_attempt_at) WHERE status = 'POSTING';
