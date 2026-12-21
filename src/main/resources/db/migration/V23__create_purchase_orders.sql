CREATE TABLE warehouse.purchase_order
(
    id                        UUID NOT NULL,
    warehouse_id              UUID NOT NULL,
    purchase_order_number     VARCHAR(39) NOT NULL,
    idempotency_key           VARCHAR(100) NOT NULL,
    request_hash              VARCHAR(64) NOT NULL,
    seller_id                 UUID NOT NULL,
    seller_code               VARCHAR(36) NOT NULL,
    legal_name                VARCHAR(200) NOT NULL,
    gst_number                VARCHAR(15),
    address_line_1            VARCHAR(255) NOT NULL,
    address_line_2            VARCHAR(255),
    city                      VARCHAR(100) NOT NULL,
    state                     VARCHAR(100) NOT NULL,
    postal_code               VARCHAR(6) NOT NULL,
    country_code              VARCHAR(2) NOT NULL,
    agreement_id              UUID NOT NULL,
    agreement_number          VARCHAR(40) NOT NULL,
    agreement_version         BIGINT NOT NULL,
    payment_cycle_days        INTEGER NOT NULL,
    payment_due_basis         VARCHAR(32) NOT NULL,
    ownership_transfer_point  VARCHAR(32) NOT NULL,
    effective_from            DATE NOT NULL,
    effective_until           DATE NOT NULL,
    prepared_at               TIMESTAMP WITH TIME ZONE NOT NULL,
    status                    VARCHAR(24) NOT NULL,
    currency                  VARCHAR(3) NOT NULL,
    subtotal                  NUMERIC(30, 2) NOT NULL,
    tax_amount                NUMERIC(30, 2) NOT NULL,
    total_amount              NUMERIC(30, 2) NOT NULL,
    ordered_at                TIMESTAMP WITH TIME ZONE NOT NULL,
    expected_delivery_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    created_by                UUID NOT NULL,
    updated_by                UUID NOT NULL,
    updated_at                TIMESTAMP WITH TIME ZONE NOT NULL,
    version                   BIGINT NOT NULL,
    CONSTRAINT pk_purchase_order PRIMARY KEY (id),
    CONSTRAINT fk_purchase_order_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouse.warehouse (id),
    CONSTRAINT uq_purchase_order_number UNIQUE (purchase_order_number),
    CONSTRAINT uq_purchase_order_key UNIQUE (warehouse_id, idempotency_key),
    CONSTRAINT chk_purchase_order_status CHECK (status IN ('ISSUED', 'ON_HOLD', 'CANCELLED', 'PARTIALLY_RECEIVED', 'RECEIVED', 'CLOSED')),
    CONSTRAINT chk_purchase_order_dates CHECK (expected_delivery_at > ordered_at AND prepared_at <= ordered_at),
    CONSTRAINT chk_purchase_order_amounts CHECK (currency = 'INR' AND subtotal > 0 AND tax_amount >= 0
        AND total_amount = subtotal + tax_amount),
    CONSTRAINT chk_purchase_order_terms CHECK (agreement_version >= 0 AND payment_cycle_days BETWEEN 0 AND 365
        AND payment_due_basis IN ('GOODS_ACCEPTANCE', 'INVOICE_RECEIPT')
        AND ownership_transfer_point IN ('GOODS_ACCEPTANCE', 'GOODS_RECEIPT')
        AND effective_until >= effective_from),
    CONSTRAINT chk_purchase_order_version CHECK (version >= 0)
);

CREATE INDEX idx_purchase_order_warehouse_date ON warehouse.purchase_order (warehouse_id, ordered_at DESC, id);
CREATE INDEX idx_purchase_order_seller_status ON warehouse.purchase_order (seller_id, status);

CREATE TABLE warehouse.purchase_order_item
(
    id                        UUID NOT NULL,
    purchase_order_id         UUID NOT NULL,
    line_number               INTEGER NOT NULL,
    sku_id                    UUID NOT NULL,
    seller_listing_id         UUID NOT NULL,
    listing_version           BIGINT NOT NULL,
    sku_code                  VARCHAR(64) NOT NULL,
    sku_name                  VARCHAR(200) NOT NULL,
    seller_sku_code           VARCHAR(80) NOT NULL,
    pack_quantity             NUMERIC(10, 3) NOT NULL,
    unit_of_measure           VARCHAR(16) NOT NULL,
    storage_type              VARCHAR(16) NOT NULL,
    perishable                BOOLEAN NOT NULL,
    minimum_order_quantity    INTEGER NOT NULL,
    lead_time_days            INTEGER NOT NULL,
    ordered_quantity          INTEGER NOT NULL,
    received_quantity         INTEGER NOT NULL,
    accepted_quantity         INTEGER NOT NULL,
    rejected_quantity         INTEGER NOT NULL,
    unit_cost                 NUMERIC(16, 2) NOT NULL,
    line_amount               NUMERIC(26, 2) NOT NULL,
    tax_amount                NUMERIC(26, 2) NOT NULL,
    CONSTRAINT pk_purchase_order_item PRIMARY KEY (id),
    CONSTRAINT fk_purchase_order_item_order FOREIGN KEY (purchase_order_id) REFERENCES warehouse.purchase_order (id),
    CONSTRAINT uq_purchase_order_item_line UNIQUE (purchase_order_id, line_number),
    CONSTRAINT uq_purchase_order_item_sku UNIQUE (purchase_order_id, sku_id),
    CONSTRAINT uq_purchase_order_item_listing UNIQUE (purchase_order_id, seller_listing_id),
    CONSTRAINT chk_purchase_order_item_terms CHECK (line_number BETWEEN 1 AND 500 AND pack_quantity > 0
        AND listing_version >= 0 AND lead_time_days >= 0 AND minimum_order_quantity > 0
        AND ordered_quantity >= minimum_order_quantity),
    CONSTRAINT chk_purchase_order_item_receipts CHECK (received_quantity >= 0 AND accepted_quantity >= 0
        AND rejected_quantity >= 0 AND accepted_quantity <= ordered_quantity
        AND accepted_quantity <= received_quantity - rejected_quantity),
    CONSTRAINT chk_purchase_order_item_amounts CHECK (unit_cost > 0 AND tax_amount >= 0
        AND line_amount = unit_cost * ordered_quantity)
);

CREATE TABLE warehouse.purchase_order_status_history
(
    id                        UUID NOT NULL,
    purchase_order_id         UUID NOT NULL,
    order_version             BIGINT NOT NULL,
    previous_status           VARCHAR(24),
    new_status                VARCHAR(24) NOT NULL,
    reason                    VARCHAR(500),
    changed_by                UUID NOT NULL,
    changed_at                TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_purchase_order_status_history PRIMARY KEY (id),
    CONSTRAINT fk_purchase_order_history_order FOREIGN KEY (purchase_order_id) REFERENCES warehouse.purchase_order (id),
    CONSTRAINT uq_purchase_order_history_version UNIQUE (purchase_order_id, order_version),
    CONSTRAINT chk_purchase_order_history_previous CHECK (previous_status IN ('ISSUED', 'ON_HOLD', 'CANCELLED', 'PARTIALLY_RECEIVED', 'RECEIVED', 'CLOSED')),
    CONSTRAINT chk_purchase_order_history_new CHECK (new_status IN ('ISSUED', 'ON_HOLD', 'CANCELLED', 'PARTIALLY_RECEIVED', 'RECEIVED', 'CLOSED')),
    CONSTRAINT chk_purchase_order_history_reason CHECK (new_status NOT IN ('ON_HOLD', 'CANCELLED')
        OR (reason IS NOT NULL AND btrim(reason) <> '')),
    CONSTRAINT chk_purchase_order_history_version CHECK ((order_version = 0 AND previous_status IS NULL AND new_status = 'ISSUED')
        OR (order_version > 0 AND previous_status IS NOT NULL AND previous_status <> new_status))
);
