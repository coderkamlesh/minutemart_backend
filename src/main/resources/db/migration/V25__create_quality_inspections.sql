ALTER TABLE warehouse.goods_receipt
    DROP CONSTRAINT chk_goods_receipt_status,
    ADD CONSTRAINT chk_goods_receipt_status CHECK (status IN
        ('PENDING_INSPECTION', 'PARTIALLY_INSPECTED', 'ACCEPTED', 'PARTIALLY_ACCEPTED', 'REJECTED'));

CREATE INDEX idx_goods_receipt_pending_inspection ON warehouse.goods_receipt (warehouse_id, status, received_at, id);

CREATE TABLE warehouse.quality_inspection
(
    id                        UUID NOT NULL,
    goods_receipt_item_id     UUID NOT NULL,
    inspected_by              UUID NOT NULL,
    result                    VARCHAR(24) NOT NULL,
    accepted_quantity         INTEGER NOT NULL,
    rejected_quantity         INTEGER NOT NULL,
    rejection_reason          VARCHAR(500),
    inspected_at              TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_quality_inspection PRIMARY KEY (id),
    CONSTRAINT fk_quality_inspection_receipt_item FOREIGN KEY (goods_receipt_item_id)
        REFERENCES warehouse.goods_receipt_item (id),
    CONSTRAINT uq_quality_inspection_receipt_item UNIQUE (goods_receipt_item_id),
    CONSTRAINT chk_quality_inspection_result CHECK (
        (result = 'ACCEPTED' AND accepted_quantity > 0 AND rejected_quantity = 0)
        OR (result = 'PARTIALLY_ACCEPTED' AND accepted_quantity > 0 AND rejected_quantity > 0)
        OR (result = 'REJECTED' AND accepted_quantity = 0 AND rejected_quantity > 0)
    ),
    CONSTRAINT chk_quality_inspection_reason CHECK (
        (rejected_quantity = 0 AND rejection_reason IS NULL)
        OR (rejected_quantity > 0 AND rejection_reason IS NOT NULL AND btrim(rejection_reason) <> '')
    )
);

ALTER TABLE warehouse.goods_receipt_item
    ADD CONSTRAINT chk_receipt_item_inspection_complete CHECK (
        (accepted_quantity = 0 AND rejected_quantity = 0)
        OR accepted_quantity = received_quantity - rejected_quantity
    );
