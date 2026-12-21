CREATE TABLE store.store_staff
(
    id              UUID NOT NULL,
    store_id        UUID NOT NULL,
    account_id      UUID NOT NULL,
    designation     VARCHAR(32) NOT NULL,
    status          VARCHAR(16) NOT NULL,
    created_by      UUID NOT NULL,
    updated_by      UUID NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    version         BIGINT NOT NULL,
    CONSTRAINT pk_store_staff PRIMARY KEY (id),
    CONSTRAINT fk_store_staff_store FOREIGN KEY (store_id) REFERENCES store.dark_store (id),
    CONSTRAINT uq_store_staff_account UNIQUE (store_id, account_id),
    CONSTRAINT chk_store_staff_version CHECK (version >= 0),
    CONSTRAINT chk_store_staff_designation CHECK (designation IN ('MANAGER', 'RECEIVER', 'STORE_KEEPER', 'PICKER', 'PACKER', 'DISPATCHER')),
    CONSTRAINT chk_store_staff_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE INDEX idx_store_staff_account_status ON store.store_staff (account_id, status);
CREATE INDEX idx_store_staff_roster ON store.store_staff (store_id, created_at, id);

CREATE TABLE store.store_staff_history
(
    id              UUID NOT NULL,
    staff_id        UUID NOT NULL,
    staff_version   BIGINT NOT NULL,
    designation     VARCHAR(32) NOT NULL,
    status          VARCHAR(16) NOT NULL,
    changed_by      UUID NOT NULL,
    changed_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_store_staff_history PRIMARY KEY (id),
    CONSTRAINT fk_store_staff_history_staff FOREIGN KEY (staff_id) REFERENCES store.store_staff (id),
    CONSTRAINT uq_store_staff_history_version UNIQUE (staff_id, staff_version),
    CONSTRAINT chk_store_staff_history_version CHECK (staff_version >= 0),
    CONSTRAINT chk_store_staff_history_designation CHECK (designation IN ('MANAGER', 'RECEIVER', 'STORE_KEEPER', 'PICKER', 'PACKER', 'DISPATCHER')),
    CONSTRAINT chk_store_staff_history_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);
