ALTER TABLE "order".customer_order
    ADD COLUMN pick_task_id UUID,
    ADD COLUMN picker_account_id UUID,
    ADD COLUMN pick_claimed_at TIMESTAMP WITH TIME ZONE,
    ADD CONSTRAINT uq_order_pick_task UNIQUE (pick_task_id),
    ADD CONSTRAINT chk_order_pick_claim CHECK (
        (pick_task_id IS NULL AND picker_account_id IS NULL AND pick_claimed_at IS NULL)
        OR (status = 'CONFIRMED' AND finished_at IS NOT NULL AND pick_task_id IS NOT NULL
            AND picker_account_id IS NOT NULL AND pick_claimed_at IS NOT NULL
            AND pick_claimed_at < finished_at + INTERVAL '15 minutes'));

CREATE INDEX idx_order_confirmed_pick ON "order".customer_order (status, id);

CREATE SCHEMA IF NOT EXISTS fulfillment;

CREATE TABLE fulfillment.pick_task (
    id UUID NOT NULL,
    order_id UUID NOT NULL,
    reservation_id UUID NOT NULL,
    store_id UUID NOT NULL,
    assigned_account_id UUID,
    status VARCHAR(24) NOT NULL,
    deadline TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    claimed_at TIMESTAMP WITH TIME ZONE,
    next_attempt_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT pk_pick_task PRIMARY KEY (id),
    CONSTRAINT uq_pick_task_order UNIQUE (order_id),
    CONSTRAINT uq_pick_task_reservation UNIQUE (reservation_id),
    CONSTRAINT chk_pick_task_state CHECK (
        (status = 'READY' AND assigned_account_id IS NULL AND claimed_at IS NULL AND next_attempt_at IS NULL)
        OR (status = 'CLAIMING' AND assigned_account_id IS NOT NULL AND claimed_at IS NULL AND next_attempt_at IS NOT NULL)
        OR (status = 'CLAIMED' AND assigned_account_id IS NOT NULL AND claimed_at IS NOT NULL AND next_attempt_at IS NULL)
        OR (status = 'REVIEW_REQUIRED' AND next_attempt_at IS NULL))
);

CREATE INDEX idx_pick_task_store ON fulfillment.pick_task (store_id, deadline, id);
CREATE INDEX idx_pick_task_retry ON fulfillment.pick_task (next_attempt_at) WHERE status = 'CLAIMING';
CREATE INDEX idx_pick_task_deadline ON fulfillment.pick_task (deadline) WHERE status <> 'REVIEW_REQUIRED';
