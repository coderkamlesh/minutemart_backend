CREATE SCHEMA IF NOT EXISTS store;

CREATE TABLE store.dark_store
(
    id                  UUID NOT NULL,
    code                VARCHAR(32) NOT NULL,
    replenishment_warehouse_id UUID NOT NULL,
    timezone            VARCHAR(64) NOT NULL,
    accepting_orders    BOOLEAN NOT NULL DEFAULT FALSE,
    name                VARCHAR(150) NOT NULL,
    address             VARCHAR(255) NOT NULL,
    city                VARCHAR(100) NOT NULL,
    state               VARCHAR(100) NOT NULL,
    postal_code         VARCHAR(6) NOT NULL,
    latitude            NUMERIC(9, 6) NOT NULL,
    longitude           NUMERIC(9, 6) NOT NULL,
    storage_capacity_m3 NUMERIC(15, 3) NOT NULL,
    status              VARCHAR(16) NOT NULL,
    created_by          UUID NOT NULL,
    updated_by          UUID NOT NULL,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    version             BIGINT NOT NULL,
    CONSTRAINT pk_store PRIMARY KEY (id),
    CONSTRAINT uq_store_code UNIQUE (code),
    CONSTRAINT chk_store_code CHECK (code ~ '^[A-Z0-9][A-Z0-9_-]{0,31}$'),
    CONSTRAINT chk_store_details CHECK (btrim(name) <> '' AND btrim(address) <> ''
        AND btrim(city) <> '' AND btrim(state) <> ''),
    CONSTRAINT chk_store_postal_code CHECK (postal_code ~ '^[1-9][0-9]{5}$'),
    CONSTRAINT chk_store_coordinates CHECK (latitude BETWEEN -90 AND 90 AND longitude BETWEEN -180 AND 180),
    CONSTRAINT chk_store_capacity CHECK (storage_capacity_m3 > 0),
    CONSTRAINT chk_store_timezone CHECK (timezone = 'Asia/Kolkata'),
    CONSTRAINT chk_store_acceptance CHECK (NOT accepting_orders OR status = 'ACTIVE'),
    CONSTRAINT chk_store_version CHECK (version >= 0),
    CONSTRAINT chk_store_status CHECK (status IN ('DRAFT', 'ACTIVE', 'INACTIVE'))
);

CREATE INDEX idx_store_status_code ON store.dark_store (status, code);
CREATE INDEX idx_store_warehouse ON store.dark_store (replenishment_warehouse_id);

CREATE TABLE store.store_operational_history
(
    id               UUID NOT NULL,
    store_id         UUID NOT NULL,
    store_version    BIGINT NOT NULL,
    action           VARCHAR(32) NOT NULL,
    previous_status  VARCHAR(16),
    new_status       VARCHAR(16) NOT NULL,
    accepting_orders BOOLEAN NOT NULL,
    reason           VARCHAR(500),
    changed_by       UUID NOT NULL,
    changed_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_store_operational_history PRIMARY KEY (id),
    CONSTRAINT fk_store_history_store FOREIGN KEY (store_id) REFERENCES store.dark_store (id),
    CONSTRAINT uq_store_history_version UNIQUE (store_id, store_version),
    CONSTRAINT chk_store_history_version CHECK (store_version >= 0),
    CONSTRAINT chk_store_history_transition CHECK (
        (action = 'CREATED' AND previous_status IS NULL AND new_status = 'DRAFT')
        OR (action = 'ACTIVATED' AND previous_status IS NOT NULL
            AND previous_status IN ('DRAFT', 'INACTIVE') AND new_status = 'ACTIVE')
        OR (action = 'DEACTIVATED' AND previous_status IS NOT NULL
            AND previous_status = 'ACTIVE' AND new_status = 'INACTIVE')
    ),
    CONSTRAINT chk_store_history_acceptance CHECK (NOT accepting_orders OR new_status = 'ACTIVE')
);
