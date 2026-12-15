CREATE TABLE warehouse.warehouse_zone
(
    id              UUID NOT NULL,
    warehouse_id    UUID NOT NULL,
    code            VARCHAR(32) NOT NULL,
    name            VARCHAR(150) NOT NULL,
    storage_type    VARCHAR(16) NOT NULL,
    status          VARCHAR(16) NOT NULL,
    created_by      UUID NOT NULL,
    updated_by      UUID NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    version         BIGINT NOT NULL,
    CONSTRAINT pk_warehouse_zone PRIMARY KEY (id),
    CONSTRAINT fk_warehouse_zone_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouse.warehouse (id),
    CONSTRAINT uq_warehouse_zone_code UNIQUE (warehouse_id, code),
    CONSTRAINT chk_warehouse_zone_code CHECK (code ~ '^[A-Z0-9][A-Z0-9_-]{0,31}$'),
    CONSTRAINT chk_warehouse_zone_name CHECK (btrim(name) <> ''),
    CONSTRAINT chk_warehouse_zone_storage_type CHECK (storage_type IN ('AMBIENT', 'CHILLED', 'FROZEN', 'DRY')),
    CONSTRAINT chk_warehouse_zone_status CHECK (status IN ('DRAFT', 'ACTIVE', 'INACTIVE'))
);

CREATE TABLE warehouse.warehouse_bin
(
    id              UUID NOT NULL,
    zone_id         UUID NOT NULL,
    bin_code        VARCHAR(32) NOT NULL,
    capacity_m3     NUMERIC(15, 3) NOT NULL,
    status          VARCHAR(16) NOT NULL,
    created_by      UUID NOT NULL,
    updated_by      UUID NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    version         BIGINT NOT NULL,
    CONSTRAINT pk_warehouse_bin PRIMARY KEY (id),
    CONSTRAINT fk_warehouse_bin_zone FOREIGN KEY (zone_id) REFERENCES warehouse.warehouse_zone (id),
    CONSTRAINT uq_warehouse_bin_code UNIQUE (zone_id, bin_code),
    CONSTRAINT chk_warehouse_bin_code CHECK (bin_code ~ '^[A-Z0-9][A-Z0-9_-]{0,31}$'),
    CONSTRAINT chk_warehouse_bin_capacity CHECK (capacity_m3 > 0),
    CONSTRAINT chk_warehouse_bin_status CHECK (status IN ('DRAFT', 'ACTIVE', 'INACTIVE'))
);
