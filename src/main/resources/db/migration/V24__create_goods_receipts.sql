CREATE TABLE warehouse.goods_receipt
(
    id                        UUID NOT NULL,
    grn_number                VARCHAR(40) NOT NULL,
    idempotency_key           VARCHAR(100) NOT NULL,
    request_hash              VARCHAR(64) NOT NULL,
    purchase_order_id         UUID NOT NULL,
    warehouse_id              UUID NOT NULL,
    received_by               UUID NOT NULL,
    received_at               TIMESTAMP WITH TIME ZONE NOT NULL,
    status                    VARCHAR(24) NOT NULL,
    version                   BIGINT NOT NULL,
    CONSTRAINT pk_goods_receipt PRIMARY KEY (id),
    CONSTRAINT uq_goods_receipt_number UNIQUE (grn_number),
    CONSTRAINT uq_goods_receipt_key UNIQUE (warehouse_id, idempotency_key),
    CONSTRAINT fk_goods_receipt_order FOREIGN KEY (purchase_order_id) REFERENCES warehouse.purchase_order (id),
    CONSTRAINT fk_goods_receipt_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouse.warehouse (id),
    CONSTRAINT chk_goods_receipt_status CHECK (status IN ('PENDING_INSPECTION')),
    CONSTRAINT chk_goods_receipt_version CHECK (version >= 0)
);

CREATE INDEX idx_goods_receipt_warehouse_date ON warehouse.goods_receipt (warehouse_id, received_at DESC, id);
CREATE INDEX idx_goods_receipt_order_date ON warehouse.goods_receipt (purchase_order_id, received_at DESC, id);

CREATE TABLE warehouse.goods_receipt_item
(
    id                        UUID NOT NULL,
    goods_receipt_id          UUID NOT NULL,
    line_number               INTEGER NOT NULL,
    purchase_order_item_id    UUID NOT NULL,
    sku_id                    UUID NOT NULL,
    batch_number              VARCHAR(80) NOT NULL,
    manufactured_at           DATE,
    expiry_date               DATE,
    received_quantity         INTEGER NOT NULL,
    accepted_quantity         INTEGER NOT NULL,
    rejected_quantity         INTEGER NOT NULL,
    CONSTRAINT pk_goods_receipt_item PRIMARY KEY (id),
    CONSTRAINT fk_goods_receipt_item_receipt FOREIGN KEY (goods_receipt_id) REFERENCES warehouse.goods_receipt (id),
    CONSTRAINT fk_goods_receipt_item_order_item FOREIGN KEY (purchase_order_item_id)
        REFERENCES warehouse.purchase_order_item (id),
    CONSTRAINT uq_goods_receipt_item_line UNIQUE (goods_receipt_id, line_number),
    CONSTRAINT uq_goods_receipt_item_batch UNIQUE (goods_receipt_id, purchase_order_item_id, batch_number),
    CONSTRAINT chk_goods_receipt_item_line CHECK (line_number BETWEEN 1 AND 500),
    CONSTRAINT chk_goods_receipt_item_batch CHECK (btrim(batch_number) <> ''),
    CONSTRAINT chk_goods_receipt_item_dates CHECK (expiry_date > manufactured_at),
    CONSTRAINT chk_goods_receipt_item_quantities CHECK (received_quantity > 0 AND accepted_quantity >= 0
        AND rejected_quantity >= 0 AND accepted_quantity <= received_quantity - rejected_quantity)
);

CREATE INDEX idx_goods_receipt_item_order_item ON warehouse.goods_receipt_item (purchase_order_item_id);
