CREATE SCHEMA IF NOT EXISTS inventory;

CREATE TABLE inventory.stock_location
(
    id              UUID NOT NULL,
    location_type   VARCHAR(24) NOT NULL,
    reference_id    UUID NOT NULL,
    status          VARCHAR(16) NOT NULL,
    CONSTRAINT pk_stock_location PRIMARY KEY (id),
    CONSTRAINT uq_stock_location_reference UNIQUE (location_type, reference_id),
    CONSTRAINT chk_stock_location_type CHECK (location_type = 'WAREHOUSE'),
    CONSTRAINT chk_stock_location_status CHECK (status = 'ACTIVE')
);

CREATE TABLE inventory.inventory_batch
(
    id              UUID NOT NULL,
    sku_id          UUID NOT NULL,
    seller_id       UUID NOT NULL,
    batch_number    VARCHAR(80) NOT NULL,
    manufacture_date DATE,
    expiry_date     DATE,
    unit_cost       NUMERIC(16, 2) NOT NULL,
    currency        VARCHAR(3) NOT NULL,
    pack_volume_m3  NUMERIC(27, 15) NOT NULL,
    status          VARCHAR(16) NOT NULL,
    CONSTRAINT pk_inventory_batch PRIMARY KEY (id),
    CONSTRAINT uq_inventory_batch_sku UNIQUE (id, sku_id),
    CONSTRAINT chk_inventory_batch_number CHECK (btrim(batch_number) <> ''),
    CONSTRAINT chk_inventory_batch_dates CHECK (expiry_date > manufacture_date),
    CONSTRAINT chk_inventory_batch_cost CHECK (unit_cost > 0 AND currency = 'INR'),
    CONSTRAINT chk_inventory_batch_volume CHECK (pack_volume_m3 > 0),
    CONSTRAINT chk_inventory_batch_status CHECK (status = 'ACTIVE')
);

-- Missing dates must compare equal for repeat deliveries of the same lot.
CREATE UNIQUE INDEX uq_inventory_batch_lot ON inventory.inventory_batch
    (sku_id, seller_id, batch_number, COALESCE(manufacture_date, DATE '-infinity'),
     COALESCE(expiry_date, DATE '-infinity'), unit_cost, currency, pack_volume_m3);

CREATE TABLE inventory.stock
(
    id                  UUID NOT NULL,
    stock_location_id   UUID NOT NULL,
    sku_id              UUID NOT NULL,
    batch_id            UUID NOT NULL,
    bin_id              UUID NOT NULL,
    on_hand_quantity    BIGINT NOT NULL,
    reserved_quantity   BIGINT NOT NULL,
    blocked_quantity    BIGINT NOT NULL,
    version             BIGINT NOT NULL,
    CONSTRAINT pk_stock PRIMARY KEY (id),
    CONSTRAINT fk_stock_location FOREIGN KEY (stock_location_id) REFERENCES inventory.stock_location (id),
    CONSTRAINT fk_stock_batch_sku FOREIGN KEY (batch_id, sku_id) REFERENCES inventory.inventory_batch (id, sku_id),
    CONSTRAINT uq_stock_location_batch_bin UNIQUE (stock_location_id, batch_id, bin_id),
    CONSTRAINT chk_stock_quantities CHECK (on_hand_quantity >= 0 AND reserved_quantity >= 0
        AND blocked_quantity >= 0 AND reserved_quantity <= on_hand_quantity - blocked_quantity),
    CONSTRAINT chk_stock_version CHECK (version >= 0)
);

CREATE INDEX idx_stock_location_sku ON inventory.stock (stock_location_id, sku_id);

CREATE TABLE inventory.stock_movement
(
    id              UUID NOT NULL,
    stock_id        UUID NOT NULL,
    movement_type   VARCHAR(24) NOT NULL,
    quantity        BIGINT NOT NULL,
    reference_type  VARCHAR(24) NOT NULL,
    reference_id    UUID NOT NULL,
    performed_by    UUID NOT NULL,
    occurred_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    recorded_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_stock_movement PRIMARY KEY (id),
    CONSTRAINT fk_stock_movement_stock FOREIGN KEY (stock_id) REFERENCES inventory.stock (id),
    CONSTRAINT uq_stock_movement_reference UNIQUE (reference_type, reference_id),
    CONSTRAINT chk_stock_movement_type CHECK (movement_type = 'PUTAWAY' AND reference_type = 'PUTAWAY_ITEM'),
    CONSTRAINT chk_stock_movement_quantity CHECK (quantity > 0)
);

CREATE INDEX idx_stock_movement_stock_time ON inventory.stock_movement (stock_id, occurred_at);
