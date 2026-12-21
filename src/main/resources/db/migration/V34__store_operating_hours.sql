CREATE TABLE store.store_operating_hour
(
    id UUID NOT NULL,
    store_id UUID NOT NULL,
    day_of_week VARCHAR(9) NOT NULL,
    opens_at TIME,
    closes_at TIME,
    is_closed BOOLEAN NOT NULL,
    is_24_hours BOOLEAN NOT NULL,
    closes_next_day BOOLEAN NOT NULL,
    created_by UUID NOT NULL,
    updated_by UUID NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL,
    CONSTRAINT pk_store_operating_hour PRIMARY KEY (id),
    CONSTRAINT fk_store_operating_hour_store FOREIGN KEY (store_id) REFERENCES store.dark_store (id),
    CONSTRAINT uq_store_operating_hour_day UNIQUE (store_id, day_of_week),
    CONSTRAINT chk_store_operating_hour_version CHECK (version >= 0),
    CONSTRAINT chk_store_operating_hour_day CHECK (day_of_week IN
        ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY')),
    CONSTRAINT chk_store_operating_hour_window CHECK (
        (is_closed <> is_24_hours AND NOT closes_next_day AND opens_at IS NULL AND closes_at IS NULL)
        OR (NOT is_closed AND NOT is_24_hours AND opens_at IS NOT NULL AND closes_at IS NOT NULL
            AND opens_at < TIME '24:00' AND closes_at < TIME '24:00'
            AND ((closes_next_day AND opens_at > closes_at)
                OR (NOT closes_next_day AND opens_at < closes_at)))
    )
);

CREATE TABLE store.store_schedule_exception
(
    id UUID NOT NULL,
    store_id UUID NOT NULL,
    exception_date DATE NOT NULL,
    reason VARCHAR(500) NOT NULL,
    opens_at TIME,
    closes_at TIME,
    is_closed BOOLEAN NOT NULL,
    is_24_hours BOOLEAN NOT NULL,
    closes_next_day BOOLEAN NOT NULL,
    created_by UUID NOT NULL,
    updated_by UUID NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL,
    CONSTRAINT pk_store_schedule_exception PRIMARY KEY (id),
    CONSTRAINT fk_store_schedule_exception_store FOREIGN KEY (store_id) REFERENCES store.dark_store (id),
    CONSTRAINT uq_store_schedule_exception_day UNIQUE (store_id, exception_date),
    CONSTRAINT chk_store_schedule_exception_version CHECK (version >= 0),
    CONSTRAINT chk_store_schedule_exception_reason CHECK (btrim(reason) <> ''),
    CONSTRAINT chk_store_schedule_exception_window CHECK (
        (is_closed <> is_24_hours AND NOT closes_next_day AND opens_at IS NULL AND closes_at IS NULL)
        OR (NOT is_closed AND NOT is_24_hours AND opens_at IS NOT NULL AND closes_at IS NOT NULL
            AND opens_at < TIME '24:00' AND closes_at < TIME '24:00'
            AND ((closes_next_day AND opens_at > closes_at)
                OR (NOT closes_next_day AND opens_at < closes_at)))
    )
);

ALTER TABLE store.store_operational_history DROP CONSTRAINT chk_store_history_transition;
ALTER TABLE store.store_operational_history ADD CONSTRAINT chk_store_history_transition CHECK (
    (action = 'CREATED' AND previous_status IS NULL AND new_status = 'DRAFT')
    OR (action = 'ACTIVATED' AND previous_status IS NOT NULL
        AND previous_status IN ('DRAFT', 'INACTIVE') AND new_status = 'ACTIVE')
    OR (action = 'DEACTIVATED' AND previous_status IS NOT NULL
        AND previous_status = 'ACTIVE' AND new_status = 'INACTIVE')
    OR (previous_status IS NOT NULL AND previous_status = 'ACTIVE' AND new_status = 'ACTIVE'
        AND reason IS NOT NULL AND btrim(reason) <> ''
        AND ((action = 'ORDERS_PAUSED' AND NOT accepting_orders)
            OR (action = 'ORDERS_RESUMED' AND accepting_orders)))
);
