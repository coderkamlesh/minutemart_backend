ALTER TABLE warehouse.purchase_order_item
    ADD COLUMN pack_length_cm NUMERIC(8, 3),
    ADD COLUMN pack_width_cm NUMERIC(8, 3),
    ADD COLUMN pack_height_cm NUMERIC(8, 3),
    ADD CONSTRAINT chk_purchase_order_item_pack_dimensions CHECK (
        (pack_length_cm IS NULL AND pack_width_cm IS NULL AND pack_height_cm IS NULL)
        OR (pack_length_cm IS NOT NULL AND pack_width_cm IS NOT NULL AND pack_height_cm IS NOT NULL
            AND pack_length_cm > 0 AND pack_width_cm > 0 AND pack_height_cm > 0)
    );

ALTER TABLE warehouse.goods_receipt_item
    ADD COLUMN allocated_quantity INTEGER NOT NULL DEFAULT 0,
    ADD CONSTRAINT chk_receipt_item_allocated CHECK (allocated_quantity BETWEEN 0 AND accepted_quantity);

ALTER TABLE warehouse.warehouse_bin
    ADD COLUMN occupied_volume_m3 NUMERIC(27, 15) NOT NULL DEFAULT 0,
    ADD CONSTRAINT chk_warehouse_bin_occupied CHECK (occupied_volume_m3 BETWEEN 0 AND capacity_m3);

CREATE TABLE warehouse.putaway
(
    id                        UUID NOT NULL,
    goods_receipt_id          UUID NOT NULL,
    warehouse_id              UUID NOT NULL,
    idempotency_key           VARCHAR(100) NOT NULL,
    request_hash              VARCHAR(64) NOT NULL,
    status                    VARCHAR(24) NOT NULL,
    completed_by              UUID NOT NULL,
    completed_at              TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_putaway PRIMARY KEY (id),
    CONSTRAINT fk_putaway_receipt FOREIGN KEY (goods_receipt_id) REFERENCES warehouse.goods_receipt (id),
    CONSTRAINT fk_putaway_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouse.warehouse (id),
    CONSTRAINT uq_putaway_key UNIQUE (warehouse_id, idempotency_key),
    CONSTRAINT chk_putaway_status CHECK (status = 'COMPLETED')
);

CREATE INDEX idx_putaway_warehouse ON warehouse.putaway (warehouse_id, completed_at DESC, id);
CREATE INDEX idx_putaway_receipt ON warehouse.putaway (goods_receipt_id);

CREATE TABLE warehouse.putaway_item
(
    id                        UUID NOT NULL,
    putaway_id                UUID NOT NULL,
    line_number               INTEGER NOT NULL,
    goods_receipt_item_id     UUID NOT NULL,
    bin_id                    UUID NOT NULL,
    quantity                  INTEGER NOT NULL,
    pack_volume_m3            NUMERIC(27, 15) NOT NULL,
    CONSTRAINT pk_putaway_item PRIMARY KEY (id),
    CONSTRAINT fk_putaway_item_putaway FOREIGN KEY (putaway_id) REFERENCES warehouse.putaway (id),
    CONSTRAINT fk_putaway_item_receipt_item FOREIGN KEY (goods_receipt_item_id) REFERENCES warehouse.goods_receipt_item (id),
    CONSTRAINT fk_putaway_item_bin FOREIGN KEY (bin_id) REFERENCES warehouse.warehouse_bin (id),
    CONSTRAINT uq_putaway_item_line UNIQUE (putaway_id, line_number),
    CONSTRAINT uq_putaway_item_batch_bin UNIQUE (putaway_id, goods_receipt_item_id, bin_id),
    CONSTRAINT chk_putaway_item_line CHECK (line_number BETWEEN 1 AND 500),
    CONSTRAINT chk_putaway_item_quantity CHECK (quantity > 0 AND pack_volume_m3 > 0)
);

CREATE INDEX idx_putaway_item_receipt ON warehouse.putaway_item (goods_receipt_item_id);
CREATE INDEX idx_putaway_item_bin ON warehouse.putaway_item (bin_id);
