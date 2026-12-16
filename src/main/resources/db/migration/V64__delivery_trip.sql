CREATE TABLE delivery.trip (
    package_id UUID NOT NULL,
    order_id UUID NOT NULL,
    assignment_id UUID NOT NULL,
    transfer_id UUID NOT NULL,
    picked_up_at TIMESTAMP WITH TIME ZONE NOT NULL,
    started_at TIMESTAMP WITH TIME ZONE NOT NULL,
    delivered_at TIMESTAMP WITH TIME ZONE,
    proof_hash BYTEA,
    proof_expires_at TIMESTAMP WITH TIME ZONE,
    version BIGINT NOT NULL,
    CONSTRAINT pk_delivery_trip PRIMARY KEY (package_id),
    CONSTRAINT uq_delivery_trip_order UNIQUE (order_id),
    CONSTRAINT uq_delivery_trip_assignment UNIQUE (assignment_id),
    CONSTRAINT uq_delivery_trip_transfer UNIQUE (transfer_id),
    CONSTRAINT fk_delivery_trip_package FOREIGN KEY (package_id)
        REFERENCES delivery.package_intake (package_id),
    CONSTRAINT fk_delivery_trip_assignment FOREIGN KEY (assignment_id)
        REFERENCES delivery.assignment_history (assignment_id),
    CONSTRAINT chk_delivery_trip_time CHECK (started_at >= picked_up_at
        AND (delivered_at IS NULL OR delivered_at >= started_at)),
    CONSTRAINT chk_delivery_trip_proof CHECK (
        (proof_hash IS NULL AND proof_expires_at IS NULL) OR
        (proof_hash IS NOT NULL AND octet_length(proof_hash) = 32 AND proof_expires_at IS NOT NULL
            AND proof_expires_at > started_at AND delivered_at IS NULL))
);

CREATE TABLE delivery.trip_operation (
    operation_id UUID NOT NULL,
    package_id UUID NOT NULL,
    actor_id UUID NOT NULL,
    outcome VARCHAR(16) NOT NULL,
    occurred_at TIMESTAMP WITH TIME ZONE NOT NULL,
    proof_hash BYTEA,
    CONSTRAINT pk_delivery_trip_operation PRIMARY KEY (operation_id),
    CONSTRAINT fk_delivery_trip_operation FOREIGN KEY (package_id)
        REFERENCES delivery.trip (package_id),
    CONSTRAINT uq_delivery_trip_outcome UNIQUE (package_id, outcome),
    CONSTRAINT chk_delivery_trip_outcome CHECK (
        (outcome = 'IN_TRANSIT' AND proof_hash IS NULL) OR
        (outcome = 'DELIVERED' AND proof_hash IS NOT NULL AND octet_length(proof_hash) = 32))
);
