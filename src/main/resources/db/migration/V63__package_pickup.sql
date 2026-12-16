CREATE TABLE delivery.pickup_proof (
    assignment_id UUID NOT NULL,
    proof_hash BYTEA NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_pickup_proof PRIMARY KEY (assignment_id),
    CONSTRAINT fk_pickup_proof_history FOREIGN KEY (assignment_id)
        REFERENCES delivery.assignment_history (assignment_id),
    CONSTRAINT chk_pickup_proof_hash CHECK (octet_length(proof_hash) = 32)
);

ALTER TABLE fulfillment.shipment_package
    DROP CONSTRAINT chk_shipment_package_custody,
    ADD COLUMN transfer_id UUID,
    ADD COLUMN pickup_assignment_id UUID,
    ADD COLUMN pickup_partner_id UUID,
    ADD COLUMN handed_over_by UUID,
    ADD COLUMN picked_up_at TIMESTAMP WITH TIME ZONE,
    ADD CONSTRAINT uq_shipment_package_transfer UNIQUE (transfer_id),
    ADD CONSTRAINT uq_shipment_package_assignment UNIQUE (pickup_assignment_id),
    ADD CONSTRAINT chk_shipment_package_custody CHECK (
        (custody = 'STORE' AND transfer_id IS NULL AND pickup_assignment_id IS NULL
            AND pickup_partner_id IS NULL AND handed_over_by IS NULL AND picked_up_at IS NULL)
        OR
        (custody = 'PARTNER' AND transfer_id IS NOT NULL AND pickup_assignment_id IS NOT NULL
            AND pickup_partner_id IS NOT NULL AND handed_over_by IS NOT NULL AND picked_up_at IS NOT NULL)
    );
