ALTER TABLE fulfillment.pick_task
    DROP CONSTRAINT chk_pick_task_state,
    ADD CONSTRAINT chk_pick_task_state CHECK (
        (status = 'READY' AND assigned_account_id IS NULL AND claimed_at IS NULL AND next_attempt_at IS NULL)
        OR (status = 'CLAIMING' AND assigned_account_id IS NOT NULL AND claimed_at IS NULL AND next_attempt_at IS NOT NULL)
        OR (status IN ('CLAIMED', 'SCANNED') AND assigned_account_id IS NOT NULL
            AND claimed_at IS NOT NULL AND next_attempt_at IS NULL)
        OR (status = 'REVIEW_REQUIRED' AND next_attempt_at IS NULL));

CREATE TABLE fulfillment.pick_scan (
    id UUID NOT NULL,
    task_id UUID NOT NULL,
    operation_id UUID NOT NULL,
    allocation_id UUID NOT NULL,
    account_id UUID NOT NULL,
    sku_id UUID NOT NULL,
    batch_id UUID NOT NULL,
    bin_id UUID NOT NULL,
    quantity BIGINT NOT NULL,
    reason VARCHAR(500),
    outcome VARCHAR(24) NOT NULL,
    scanned_packs BIGINT NOT NULL,
    remaining_packs BIGINT NOT NULL,
    recorded_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_pick_scan PRIMARY KEY (id),
    CONSTRAINT fk_pick_scan_task FOREIGN KEY (task_id) REFERENCES fulfillment.pick_task(id),
    CONSTRAINT uq_pick_scan_operation UNIQUE (task_id, operation_id),
    CONSTRAINT chk_pick_scan_quantity CHECK (quantity > 0 AND scanned_packs >= 0 AND remaining_packs >= 0),
    CONSTRAINT chk_pick_scan_outcome CHECK (
        (outcome = 'CLAIMED' AND reason IS NULL AND remaining_packs > 0)
        OR (outcome = 'SCANNED' AND reason IS NULL AND remaining_packs = 0)
        OR (outcome = 'REVIEW_REQUIRED' AND reason IS NOT NULL AND length(trim(reason)) > 0
            AND remaining_packs >= quantity))
);

CREATE INDEX idx_pick_scan_allocation ON fulfillment.pick_scan(task_id, allocation_id);
