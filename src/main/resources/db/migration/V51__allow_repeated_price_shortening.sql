-- Preserve one schedule and one history entry per distinct shortened deadline.
ALTER TABLE pricing.sku_price_history DROP CONSTRAINT uq_sku_price_history_action;

CREATE UNIQUE INDEX uq_sku_price_history_scheduled
    ON pricing.sku_price_history (price_id) WHERE action = 'SCHEDULED';

CREATE UNIQUE INDEX uq_sku_price_history_ended
    ON pricing.sku_price_history (price_id, effective_until) WHERE action = 'ENDED';

ALTER TABLE pricing.sku_price_history ADD CONSTRAINT chk_sku_price_history_ended
    CHECK (action <> 'ENDED' OR effective_until IS NOT NULL);
