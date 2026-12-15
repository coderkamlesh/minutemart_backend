CREATE TABLE inventory.replenishment_suggestion (
    id UUID CONSTRAINT pk_replenishment_suggestion PRIMARY KEY,
    store_id UUID NOT NULL,
    warehouse_id UUID NOT NULL,
    sku_id UUID NOT NULL,
    reorder_level BIGINT NOT NULL,
    maximum_stock_level BIGINT NOT NULL,
    available_quantity BIGINT NOT NULL,
    incoming_quantity BIGINT NOT NULL,
    suggested_quantity BIGINT NOT NULL,
    status VARCHAR(16) NOT NULL,
    replenishment_request_id UUID,
    evaluated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_suggestion_status CHECK(status IN ('OPEN','DISMISSED','CONVERTED','OBSOLETE')),
    CONSTRAINT chk_suggestion_request CHECK((status='CONVERTED')=(replenishment_request_id IS NOT NULL)),
    CONSTRAINT chk_suggestion_levels CHECK(reorder_level>=0 AND maximum_stock_level>reorder_level
        AND available_quantity>=0 AND incoming_quantity>=0 AND suggested_quantity>0
        AND suggested_quantity=maximum_stock_level-available_quantity-incoming_quantity)
);
CREATE UNIQUE INDEX uq_live_suggestion ON inventory.replenishment_suggestion(store_id,sku_id)
    WHERE status IN ('OPEN','DISMISSED');
CREATE INDEX idx_suggestion_store ON inventory.replenishment_suggestion(store_id,status,id);
