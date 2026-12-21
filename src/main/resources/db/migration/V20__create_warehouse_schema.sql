CREATE SCHEMA IF NOT EXISTS warehouse;

CREATE TABLE warehouse.warehouse
(
    id                  UUID NOT NULL,
    code                VARCHAR(32) NOT NULL,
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
    CONSTRAINT pk_warehouse PRIMARY KEY (id),
    CONSTRAINT uq_warehouse_code UNIQUE (code),
    CONSTRAINT chk_warehouse_code CHECK (code ~ '^[A-Z0-9][A-Z0-9_-]{0,31}$'),
    CONSTRAINT chk_warehouse_details CHECK (btrim(name) <> '' AND btrim(address) <> ''
        AND btrim(city) <> '' AND btrim(state) <> ''),
    CONSTRAINT chk_warehouse_postal_code CHECK (postal_code ~ '^[1-9][0-9]{5}$'),
    CONSTRAINT chk_warehouse_coordinates CHECK (latitude BETWEEN -90 AND 90 AND longitude BETWEEN -180 AND 180),
    CONSTRAINT chk_warehouse_capacity CHECK (storage_capacity_m3 > 0),
    CONSTRAINT chk_warehouse_status CHECK (status IN ('DRAFT', 'ACTIVE', 'INACTIVE'))
);

CREATE INDEX idx_warehouse_status_code ON warehouse.warehouse (status, code);
