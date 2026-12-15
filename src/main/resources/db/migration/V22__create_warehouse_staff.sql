CREATE TABLE warehouse.warehouse_staff
(
    id              UUID NOT NULL,
    warehouse_id    UUID NOT NULL,
    account_id      UUID NOT NULL,
    designation     VARCHAR(32) NOT NULL,
    status          VARCHAR(16) NOT NULL,
    created_by      UUID NOT NULL,
    updated_by      UUID NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    version         BIGINT NOT NULL,
    CONSTRAINT pk_warehouse_staff PRIMARY KEY (id),
    CONSTRAINT fk_warehouse_staff_warehouse FOREIGN KEY (warehouse_id) REFERENCES warehouse.warehouse (id),
    CONSTRAINT uq_warehouse_staff_account UNIQUE (warehouse_id, account_id),
    CONSTRAINT chk_warehouse_staff_designation CHECK (designation IN ('MANAGER', 'RECEIVER', 'QUALITY_INSPECTOR', 'STORE_KEEPER', 'DISPATCHER')),
    CONSTRAINT chk_warehouse_staff_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE INDEX idx_warehouse_staff_account_status ON warehouse.warehouse_staff (account_id, status);
CREATE INDEX idx_warehouse_staff_roster ON warehouse.warehouse_staff (warehouse_id, created_at, id);

CREATE TABLE warehouse.warehouse_staff_history
(
    id              UUID NOT NULL,
    staff_id        UUID NOT NULL,
    staff_version   BIGINT NOT NULL,
    designation     VARCHAR(32) NOT NULL,
    status          VARCHAR(16) NOT NULL,
    changed_by      UUID NOT NULL,
    changed_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_warehouse_staff_history PRIMARY KEY (id),
    CONSTRAINT fk_warehouse_staff_history_staff FOREIGN KEY (staff_id) REFERENCES warehouse.warehouse_staff (id),
    CONSTRAINT uq_warehouse_staff_history_version UNIQUE (staff_id, staff_version),
    CONSTRAINT chk_warehouse_staff_history_designation CHECK (designation IN ('MANAGER', 'RECEIVER', 'QUALITY_INSPECTOR', 'STORE_KEEPER', 'DISPATCHER')),
    CONSTRAINT chk_warehouse_staff_history_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);
