CREATE TABLE inventory.stock_reservation (
    id UUID CONSTRAINT pk_stock_reservation PRIMARY KEY,
    order_id UUID NOT NULL CONSTRAINT uq_reservation_order UNIQUE,
    store_id UUID NOT NULL,
    idempotency_key VARCHAR(100) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    status VARCHAR(16) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    confirmed_at TIMESTAMP WITH TIME ZONE,
    released_at TIMESTAMP WITH TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_reservation_key UNIQUE(store_id,idempotency_key),
    CONSTRAINT chk_reservation_deadline CHECK(expires_at>created_at),
    CONSTRAINT chk_reservation_status CHECK(status IN ('ACTIVE','CONFIRMED','RELEASED','EXPIRED')
        AND (status IN ('RELEASED','EXPIRED'))=(released_at IS NOT NULL)
        AND (status<>'CONFIRMED' OR confirmed_at IS NOT NULL))
);
CREATE INDEX idx_reservation_expiry ON inventory.stock_reservation(expires_at,id) WHERE status='ACTIVE';

CREATE TABLE inventory.stock_reservation_item (
    id UUID CONSTRAINT pk_stock_reservation_item PRIMARY KEY,
    reservation_id UUID NOT NULL CONSTRAINT fk_reservation_item REFERENCES inventory.stock_reservation(id),
    sku_id UUID NOT NULL,
    requested_quantity BIGINT NOT NULL CONSTRAINT chk_reservation_requested CHECK(requested_quantity>0),
    CONSTRAINT uq_reservation_sku UNIQUE(reservation_id,sku_id)
);

CREATE TABLE inventory.stock_reservation_allocation (
    id UUID CONSTRAINT pk_stock_reservation_allocation PRIMARY KEY,
    reservation_item_id UUID NOT NULL CONSTRAINT fk_hold_item REFERENCES inventory.stock_reservation_item(id),
    stock_id UUID NOT NULL CONSTRAINT fk_hold_stock REFERENCES inventory.stock(id),
    quantity BIGINT NOT NULL CONSTRAINT chk_hold_quantity CHECK(quantity>0),
    CONSTRAINT uq_reservation_allocation UNIQUE(reservation_item_id,stock_id)
);
CREATE INDEX idx_hold_stock ON inventory.stock_reservation_allocation(stock_id);

CREATE TABLE inventory.stock_reservation_history (
    id UUID CONSTRAINT pk_stock_reservation_history PRIMARY KEY,
    reservation_id UUID NOT NULL CONSTRAINT fk_hold_history REFERENCES inventory.stock_reservation(id),
    version BIGINT NOT NULL,
    action VARCHAR(16) NOT NULL,
    reason VARCHAR(500),
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_hold_history UNIQUE(reservation_id,version),
    CONSTRAINT chk_hold_action CHECK(action IN ('ACTIVE','CONFIRMED','RELEASED','EXPIRED'))
);
