CREATE TABLE store.store_zone
(
    id              UUID NOT NULL,
    store_id        UUID NOT NULL,
    code            VARCHAR(32) NOT NULL,
    name            VARCHAR(150) NOT NULL,
    storage_type    VARCHAR(16) NOT NULL,
    status          VARCHAR(16) NOT NULL,
    created_by      UUID NOT NULL,
    updated_by      UUID NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    version         BIGINT NOT NULL,
    CONSTRAINT pk_store_zone PRIMARY KEY (id),
    CONSTRAINT fk_store_zone_store FOREIGN KEY (store_id) REFERENCES store.dark_store (id),
    CONSTRAINT uq_store_zone_code UNIQUE (store_id, code),
    CONSTRAINT chk_store_zone_code CHECK (code ~ '^[A-Z0-9][A-Z0-9_-]{0,31}$'),
    CONSTRAINT chk_store_zone_name CHECK (btrim(name) <> ''),
    CONSTRAINT chk_store_zone_storage_type CHECK (storage_type IN ('AMBIENT', 'CHILLED', 'FROZEN', 'DRY')),
    CONSTRAINT chk_store_zone_version CHECK (version >= 0),
    CONSTRAINT chk_store_zone_status CHECK (status IN ('DRAFT', 'ACTIVE', 'INACTIVE'))
);

CREATE TABLE store.store_bin
(
    id              UUID NOT NULL,
    zone_id         UUID NOT NULL,
    bin_code        VARCHAR(32) NOT NULL,
    capacity_m3     NUMERIC(15, 3) NOT NULL,
    occupied_volume_m3 NUMERIC(27, 15) NOT NULL DEFAULT 0,
    status          VARCHAR(16) NOT NULL,
    created_by      UUID NOT NULL,
    updated_by      UUID NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    version         BIGINT NOT NULL,
    CONSTRAINT pk_store_bin PRIMARY KEY (id),
    CONSTRAINT fk_store_bin_zone FOREIGN KEY (zone_id) REFERENCES store.store_zone (id),
    CONSTRAINT uq_store_bin_code UNIQUE (zone_id, bin_code),
    CONSTRAINT chk_store_bin_code CHECK (bin_code ~ '^[A-Z0-9][A-Z0-9_-]{0,31}$'),
    CONSTRAINT chk_store_bin_occupancy CHECK (occupied_volume_m3 BETWEEN 0 AND capacity_m3
        AND (occupied_volume_m3 = 0 OR status = 'ACTIVE')),
    CONSTRAINT chk_store_bin_capacity CHECK (capacity_m3 > 0),
    CONSTRAINT chk_store_bin_version CHECK (version >= 0),
    CONSTRAINT chk_store_bin_status CHECK (status IN ('DRAFT', 'ACTIVE', 'INACTIVE'))
);
