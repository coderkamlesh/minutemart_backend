ALTER TABLE "order".customer_order
    DROP CONSTRAINT chk_order_state,
    ADD COLUMN awaiting_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN intent_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN finished_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN reconcile_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN claim_id UUID,
    ADD COLUMN cart_pending BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN refund_status VARCHAR(16) NOT NULL DEFAULT 'NONE',
    ADD CONSTRAINT chk_order_refund_status CHECK (refund_status IN ('NONE', 'PENDING', 'REFUNDED')),
    ADD CONSTRAINT chk_order_cart_pending CHECK (NOT cart_pending OR status = 'CONFIRMED'),
    ADD CONSTRAINT chk_order_state CHECK (
        (reservation_id IS NULL) = (expires_at IS NULL)
        AND (status = 'RESERVING') = (next_attempt_at IS NOT NULL)
        AND ((status IN ('RESERVING', 'STOCK_UNAVAILABLE') AND reservation_id IS NULL)
          OR (status IN ('AWAITING_PAYMENT', 'CONFIRMING', 'CONFIRMED', 'CANCELLING', 'CANCELLED')
              AND reservation_id IS NOT NULL)
          OR status = 'EXPIRED'));

UPDATE "order".customer_order SET reconcile_at = CURRENT_TIMESTAMP
WHERE status IN ('AWAITING_PAYMENT', 'EXPIRED') AND reservation_id IS NOT NULL;

CREATE INDEX idx_order_reconcile ON "order".customer_order (reconcile_at) WHERE reconcile_at IS NOT NULL;
