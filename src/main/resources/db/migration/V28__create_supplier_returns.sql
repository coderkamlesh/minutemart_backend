ALTER TABLE warehouse.goods_receipt_item
    ADD COLUMN return_quantity INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN linked_replacement_quantity INTEGER NOT NULL DEFAULT 0,
    ADD CONSTRAINT chk_receipt_item_returns CHECK (return_quantity BETWEEN 0 AND rejected_quantity),
    ADD CONSTRAINT chk_receipt_item_replacements CHECK (linked_replacement_quantity BETWEEN 0 AND accepted_quantity);

ALTER TABLE warehouse.purchase_order_item
    ADD COLUMN credited_quantity INTEGER NOT NULL DEFAULT 0,
    ADD CONSTRAINT chk_purchase_order_item_credit CHECK (
        credited_quantity BETWEEN 0 AND rejected_quantity
        AND credited_quantity <= ordered_quantity - (received_quantity - rejected_quantity)
    );

CREATE TABLE warehouse.supplier_return
(
    id                        UUID NOT NULL,
    warehouse_id              UUID NOT NULL,
    seller_id                 UUID NOT NULL,
    purchase_order_id         UUID NOT NULL,
    goods_receipt_id          UUID NOT NULL,
    return_number             VARCHAR(40) NOT NULL,
    idempotency_key           VARCHAR(100) NOT NULL,
    request_hash              VARCHAR(64) NOT NULL,
    status                    VARCHAR(24) NOT NULL,
    created_by                UUID NOT NULL,
    created_at                TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_by                UUID NOT NULL,
    updated_at                TIMESTAMP WITH TIME ZONE NOT NULL,
    dispatched_at             TIMESTAMP WITH TIME ZONE,
    resolved_at               TIMESTAMP WITH TIME ZONE,
    version                   BIGINT NOT NULL,
    CONSTRAINT pk_supplier_return PRIMARY KEY (id),
    CONSTRAINT fk_supplier_return_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouse.warehouse (id),
    CONSTRAINT fk_supplier_return_order FOREIGN KEY (purchase_order_id) REFERENCES warehouse.purchase_order (id),
    CONSTRAINT fk_supplier_return_receipt FOREIGN KEY (goods_receipt_id) REFERENCES warehouse.goods_receipt (id),
    CONSTRAINT uq_supplier_return_number UNIQUE (return_number),
    CONSTRAINT uq_supplier_return_key UNIQUE (warehouse_id, idempotency_key),
    CONSTRAINT chk_supplier_return_status CHECK (status IN ('READY_FOR_DISPATCH', 'DISPATCHED', 'RESOLVED', 'CANCELLED')),
    CONSTRAINT chk_supplier_return_lifecycle CHECK (
        (status IN ('READY_FOR_DISPATCH', 'CANCELLED') AND dispatched_at IS NULL AND resolved_at IS NULL)
        OR (status = 'DISPATCHED' AND dispatched_at IS NOT NULL AND resolved_at IS NULL)
        OR (status = 'RESOLVED' AND dispatched_at IS NOT NULL AND resolved_at IS NOT NULL)
    ),
    CONSTRAINT chk_supplier_return_version CHECK (version >= 0)
);

CREATE INDEX idx_supplier_return_list ON warehouse.supplier_return (warehouse_id, created_at DESC, id);
CREATE INDEX idx_supplier_return_receipt ON warehouse.supplier_return (goods_receipt_id);

CREATE TABLE warehouse.supplier_return_item
(
    id                        UUID NOT NULL,
    supplier_return_id        UUID NOT NULL,
    goods_receipt_item_id     UUID NOT NULL,
    purchase_order_item_id    UUID NOT NULL,
    sku_id                    UUID NOT NULL,
    quantity                  INTEGER NOT NULL,
    reason                    VARCHAR(500) NOT NULL,
    replaced_quantity         INTEGER NOT NULL,
    credited_quantity         INTEGER NOT NULL,
    CONSTRAINT pk_supplier_return_item PRIMARY KEY (id),
    CONSTRAINT fk_return_item_return FOREIGN KEY (supplier_return_id) REFERENCES warehouse.supplier_return (id),
    CONSTRAINT fk_return_item_batch FOREIGN KEY (goods_receipt_item_id) REFERENCES warehouse.goods_receipt_item (id),
    CONSTRAINT fk_return_item_order_line FOREIGN KEY (purchase_order_item_id) REFERENCES warehouse.purchase_order_item (id),
    CONSTRAINT uq_supplier_return_batch UNIQUE (supplier_return_id, goods_receipt_item_id),
    CONSTRAINT chk_return_item_reason CHECK (btrim(reason) <> ''),
    CONSTRAINT chk_return_item_quantities CHECK (quantity > 0 AND replaced_quantity >= 0
        AND credited_quantity >= 0 AND replaced_quantity <= quantity - credited_quantity)
);

CREATE TABLE warehouse.supplier_return_replacement
(
    id                        UUID NOT NULL,
    supplier_return_item_id   UUID NOT NULL,
    replacement_receipt_item_id UUID NOT NULL,
    quantity                  INTEGER NOT NULL,
    linked_by                 UUID NOT NULL,
    linked_at                 TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_supplier_return_replacement PRIMARY KEY (id),
    CONSTRAINT fk_return_replacement_item FOREIGN KEY (supplier_return_item_id) REFERENCES warehouse.supplier_return_item (id),
    CONSTRAINT fk_return_replacement_batch FOREIGN KEY (replacement_receipt_item_id) REFERENCES warehouse.goods_receipt_item (id),
    CONSTRAINT uq_return_replacement_batch UNIQUE (supplier_return_item_id, replacement_receipt_item_id),
    CONSTRAINT chk_return_replacement_quantity CHECK (quantity > 0)
);

CREATE TABLE warehouse.supplier_return_status_history
(
    id                        UUID NOT NULL,
    supplier_return_id        UUID NOT NULL,
    return_version            BIGINT NOT NULL,
    previous_status           VARCHAR(24),
    new_status                VARCHAR(24) NOT NULL,
    action                    VARCHAR(24) NOT NULL,
    supplier_return_item_id   UUID,
    quantity                  INTEGER,
    credit_note_reference     VARCHAR(100),
    credit_amount             NUMERIC(26, 2),
    reason                    VARCHAR(500),
    changed_by                UUID NOT NULL,
    changed_at                TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_supplier_return_status_history PRIMARY KEY (id),
    CONSTRAINT fk_return_history_return FOREIGN KEY (supplier_return_id) REFERENCES warehouse.supplier_return (id),
    CONSTRAINT fk_return_history_item FOREIGN KEY (supplier_return_item_id) REFERENCES warehouse.supplier_return_item (id),
    CONSTRAINT uq_return_history_version UNIQUE (supplier_return_id, return_version),
    CONSTRAINT uq_return_history_credit UNIQUE (supplier_return_item_id, credit_note_reference),
    CONSTRAINT chk_return_history_status CHECK (previous_status IN ('READY_FOR_DISPATCH', 'DISPATCHED', 'RESOLVED', 'CANCELLED') AND new_status IN ('READY_FOR_DISPATCH', 'DISPATCHED', 'RESOLVED', 'CANCELLED')),
    CONSTRAINT chk_return_history_action CHECK (action IN ('CREATED', 'DISPATCHED', 'CANCELLED', 'REPLACEMENT_LINKED', 'CREDIT_RECORDED')),
    CONSTRAINT chk_return_history_line CHECK (
        (action IN ('REPLACEMENT_LINKED', 'CREDIT_RECORDED') AND supplier_return_item_id IS NOT NULL
            AND quantity IS NOT NULL AND quantity > 0)
        OR (action NOT IN ('REPLACEMENT_LINKED', 'CREDIT_RECORDED') AND supplier_return_item_id IS NULL AND quantity IS NULL)
    ),
    CONSTRAINT chk_return_history_credit CHECK (
        (action = 'CREDIT_RECORDED' AND credit_note_reference IS NOT NULL AND btrim(credit_note_reference) <> ''
            AND credit_amount IS NOT NULL AND credit_amount > 0)
        OR (action <> 'CREDIT_RECORDED' AND credit_note_reference IS NULL AND credit_amount IS NULL)
    )
);
