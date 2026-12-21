-- Store returns, inspection and refund eligibility for failed deliveries.

CREATE TABLE delivery.return_proof (
    assignment_id UUID NOT NULL,
    proof_hash BYTEA NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_return_proof PRIMARY KEY (assignment_id),
    CONSTRAINT fk_return_proof_history FOREIGN KEY (assignment_id)
        REFERENCES delivery.assignment_history (assignment_id),
    CONSTRAINT chk_return_proof_hash CHECK (octet_length(proof_hash) = 32)
);

ALTER TABLE delivery.trip
    DROP CONSTRAINT chk_trip_state,
    ADD CONSTRAINT chk_trip_state CHECK (
        status IN ('IN_TRANSIT', 'RETRY_PENDING', 'RETURN_PENDING', 'RETURNED', 'DELIVERED')
        AND (status = 'DELIVERED') = (delivered_at IS NOT NULL)
        AND (status IN ('IN_TRANSIT', 'RETURNED') OR proof_hash IS NULL)
        AND (status <> 'RETRY_PENDING' OR attempt_number = 1)
    );

ALTER TABLE delivery.trip_operation
    DROP CONSTRAINT chk_delivery_trip_outcome,
    ADD CONSTRAINT chk_delivery_trip_outcome CHECK (
        (action = 'START' AND attempt_number = 1 AND outcome = 'IN_TRANSIT'
            AND proof_hash IS NULL AND failure_reason IS NULL)
        OR (action = 'RETRY' AND attempt_number = 2 AND outcome = 'IN_TRANSIT'
            AND proof_hash IS NULL AND failure_reason IS NULL)
        OR (action = 'COMPLETE' AND outcome = 'DELIVERED' AND failure_reason IS NULL
            AND proof_hash IS NOT NULL AND octet_length(proof_hash) = 32)
        OR (action = 'FAIL' AND proof_hash IS NULL AND failure_reason IS NOT NULL
            AND failure_reason IN ('CUSTOMER_UNAVAILABLE', 'ADDRESS_UNREACHABLE', 'CUSTOMER_REFUSED')
            AND outcome = CASE WHEN attempt_number = 2 OR failure_reason = 'CUSTOMER_REFUSED'
                THEN 'RETURN_PENDING' ELSE 'RETRY_PENDING' END)
        OR (action = 'RETURN' AND outcome = 'RETURNED'
            AND proof_hash IS NULL AND failure_reason IS NULL)
    );

CREATE TABLE fulfillment.package_return (
    package_id UUID NOT NULL,
    order_id UUID NOT NULL,
    store_id UUID NOT NULL,
    operation_id UUID NOT NULL,
    assignment_id UUID NOT NULL,
    partner_id UUID NOT NULL,
    received_by UUID NOT NULL,
    received_at TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(16) NOT NULL,
    inspection_operation_id UUID,
    inspected_by UUID,
    inspected_at TIMESTAMP WITH TIME ZONE,
    version BIGINT NOT NULL,
    CONSTRAINT pk_package_return PRIMARY KEY (package_id),
    CONSTRAINT fk_package_return_package FOREIGN KEY (package_id)
        REFERENCES fulfillment.shipment_package (id),
    CONSTRAINT uq_package_return_operation UNIQUE (operation_id),
    CONSTRAINT uq_package_return_inspection UNIQUE (inspection_operation_id),
    CONSTRAINT chk_package_return_status CHECK (status IN ('RECEIVED', 'INSPECTED')),
    CONSTRAINT chk_package_return_inspection CHECK (
        (status = 'INSPECTED') = (inspection_operation_id IS NOT NULL)
        AND (status = 'INSPECTED') = (inspected_by IS NOT NULL)
        AND (status = 'INSPECTED') = (inspected_at IS NOT NULL))
);

CREATE TABLE fulfillment.package_return_item (
    id UUID NOT NULL,
    package_id UUID NOT NULL,
    package_item_id UUID NOT NULL,
    sku_id UUID NOT NULL,
    batch_id UUID NOT NULL,
    bin_id UUID,
    quantity BIGINT NOT NULL,
    outcome VARCHAR(16) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_package_return_item PRIMARY KEY (id),
    CONSTRAINT fk_return_item_return FOREIGN KEY (package_id)
        REFERENCES fulfillment.package_return (package_id),
    CONSTRAINT fk_return_item_shipment_item FOREIGN KEY (package_item_id)
        REFERENCES fulfillment.shipment_package_item (id),
    CONSTRAINT chk_return_item_quantity CHECK (quantity > 0),
    CONSTRAINT chk_return_item_outcome CHECK (
        (outcome = 'SALEABLE' AND bin_id IS NOT NULL)
        OR (outcome IN ('DAMAGED', 'EXPIRED', 'MISSING') AND bin_id IS NULL))
);

CREATE INDEX idx_return_item_package ON fulfillment.package_return_item (package_id);

ALTER TABLE inventory.stock_movement
    DROP CONSTRAINT chk_stock_movement_type,
    ADD CONSTRAINT chk_stock_movement_type CHECK (
        (movement_type = 'PUTAWAY' AND reference_type = 'PUTAWAY_ITEM')
        OR (movement_type = 'TRANSFER_OUT' AND reference_type = 'TRANSFER_DISPATCH_ITEM')
        OR (movement_type = 'TRANSFER_IN' AND reference_type IN ('TRANSFER_RECEIPT_ITEM', 'TRANSFER_PUTAWAY_ITEM'))
        OR (movement_type IN ('ADJUSTMENT_IN', 'ADJUSTMENT_OUT', 'DAMAGE_OUT', 'EXPIRY_OUT', 'WASTAGE_OUT')
            AND reference_type = 'STOCK_ADJUSTMENT')
        OR (movement_type = 'ORDER_OUT' AND reference_type = 'ORDER_ALLOCATION')
        OR (movement_type = 'RETURN_IN' AND reference_type = 'PACKAGE_RETURN_ITEM'));

ALTER TABLE "order".customer_order
    DROP CONSTRAINT chk_order_state,
    ADD COLUMN returned_at TIMESTAMP WITH TIME ZONE,
    ADD CONSTRAINT chk_order_returned CHECK ((status = 'RETURNED') = (returned_at IS NOT NULL)),
    ADD CONSTRAINT chk_order_state CHECK (
        (reservation_id IS NULL) = (expires_at IS NULL)
        AND (status = 'RESERVING') = (next_attempt_at IS NOT NULL)
        AND ((status IN ('RESERVING', 'STOCK_UNAVAILABLE') AND reservation_id IS NULL)
          OR (status IN ('AWAITING_PAYMENT', 'CONFIRMING', 'CONFIRMED', 'CANCELLING', 'CANCELLED', 'RETURNED')
              AND reservation_id IS NOT NULL)
          OR status = 'EXPIRED'));
