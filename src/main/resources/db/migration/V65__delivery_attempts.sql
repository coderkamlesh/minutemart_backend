ALTER TABLE delivery.trip
    ADD COLUMN status VARCHAR(16),
    ADD COLUMN attempt_number INTEGER;

UPDATE delivery.trip
SET status = CASE WHEN delivered_at IS NULL THEN 'IN_TRANSIT' ELSE 'DELIVERED' END,
    attempt_number = 1;

ALTER TABLE delivery.trip
    ALTER COLUMN status SET NOT NULL,
    ALTER COLUMN attempt_number SET NOT NULL,
    ADD CONSTRAINT chk_trip_attempt CHECK (attempt_number IN (1, 2)),
    ADD CONSTRAINT chk_trip_state CHECK (
        status IN ('IN_TRANSIT', 'RETRY_PENDING', 'RETURN_PENDING', 'DELIVERED')
        AND (status = 'DELIVERED') = (delivered_at IS NOT NULL)
        AND (status = 'IN_TRANSIT' OR proof_hash IS NULL)
        AND (status <> 'RETRY_PENDING' OR attempt_number = 1)
    );

ALTER TABLE delivery.trip_operation
    DROP CONSTRAINT uq_delivery_trip_outcome,
    DROP CONSTRAINT chk_delivery_trip_outcome,
    ADD COLUMN action VARCHAR(16),
    ADD COLUMN attempt_number INTEGER,
    ADD COLUMN failure_reason VARCHAR(32);

UPDATE delivery.trip_operation
SET action = CASE WHEN outcome = 'IN_TRANSIT' THEN 'START' ELSE 'COMPLETE' END,
    attempt_number = 1;

ALTER TABLE delivery.trip_operation
    ALTER COLUMN action SET NOT NULL,
    ALTER COLUMN attempt_number SET NOT NULL,
    ADD CONSTRAINT uq_trip_attempt_action UNIQUE (package_id, attempt_number, action),
    ADD CONSTRAINT chk_trip_operation_attempt CHECK (attempt_number IN (1, 2)),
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
    );

CREATE UNIQUE INDEX uq_trip_attempt_resolution ON delivery.trip_operation (package_id, attempt_number)
    WHERE action IN ('FAIL', 'COMPLETE');
