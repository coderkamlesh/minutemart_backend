CREATE TABLE fulfillment.shipment_package (
    id UUID NOT NULL,
    task_id UUID NOT NULL,
    order_id UUID NOT NULL,
    store_id UUID NOT NULL,
    operation_id UUID NOT NULL,
    package_code VARCHAR(100) NOT NULL,
    packed_by UUID NOT NULL,
    packed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    total_packs BIGINT NOT NULL,
    custody VARCHAR(16) NOT NULL,
    CONSTRAINT pk_shipment_package PRIMARY KEY (id),
    CONSTRAINT fk_shipment_package_task FOREIGN KEY (task_id) REFERENCES fulfillment.pick_task(id),
    CONSTRAINT uq_shipment_package_task UNIQUE (task_id),
    CONSTRAINT uq_shipment_package_order UNIQUE (order_id),
    CONSTRAINT uq_shipment_package_operation UNIQUE (operation_id),
    CONSTRAINT uq_shipment_package_code UNIQUE (package_code),
    CONSTRAINT chk_shipment_package_code CHECK (btrim(package_code) <> '' AND package_code = btrim(package_code)),
    CONSTRAINT chk_shipment_package_total CHECK (total_packs > 0),
    CONSTRAINT chk_shipment_package_custody CHECK (custody = 'STORE')
);

CREATE INDEX idx_shipment_package_ready ON fulfillment.shipment_package (custody, id);

CREATE TABLE fulfillment.shipment_package_item (
    id UUID NOT NULL,
    package_id UUID NOT NULL,
    allocation_id UUID NOT NULL,
    sku_id UUID NOT NULL,
    batch_id UUID NOT NULL,
    bin_id UUID NOT NULL,
    quantity BIGINT NOT NULL,
    CONSTRAINT pk_shipment_package_item PRIMARY KEY (id),
    CONSTRAINT fk_shipment_package_item_package FOREIGN KEY (package_id) REFERENCES fulfillment.shipment_package(id),
    CONSTRAINT uq_shipment_package_item_allocation UNIQUE (package_id, allocation_id),
    CONSTRAINT chk_shipment_package_item_quantity CHECK (quantity > 0)
);
