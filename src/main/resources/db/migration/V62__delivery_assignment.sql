CREATE TABLE delivery.assignment_history (
    assignment_id UUID NOT NULL,
    operation_id UUID NOT NULL,
    package_id UUID NOT NULL,
    partner_id UUID NOT NULL,
    assigned_by UUID NOT NULL,
    assigned_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL,
    CONSTRAINT pk_delivery_assignment_history PRIMARY KEY (assignment_id),
    CONSTRAINT uq_delivery_assignment_operation UNIQUE (operation_id),
    CONSTRAINT uq_delivery_assignment_revision UNIQUE (package_id, version),
    CONSTRAINT fk_assignment_history_package FOREIGN KEY (package_id)
        REFERENCES delivery.package_intake (package_id),
    CONSTRAINT fk_assignment_history_partner FOREIGN KEY (partner_id)
        REFERENCES delivery.partner (id),
    CONSTRAINT chk_assignment_history_version CHECK (version >= 0)
);

CREATE TABLE delivery.assignment (
    package_id UUID NOT NULL,
    assignment_id UUID NOT NULL,
    partner_id UUID NOT NULL,
    assigned_by UUID NOT NULL,
    assigned_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL,
    CONSTRAINT pk_delivery_assignment PRIMARY KEY (package_id),
    CONSTRAINT uq_delivery_assignment_id UNIQUE (assignment_id),
    CONSTRAINT fk_delivery_assignment_history FOREIGN KEY (assignment_id)
        REFERENCES delivery.assignment_history (assignment_id),
    CONSTRAINT fk_delivery_assignment_package FOREIGN KEY (package_id)
        REFERENCES delivery.package_intake (package_id),
    CONSTRAINT fk_delivery_assignment_partner FOREIGN KEY (partner_id)
        REFERENCES delivery.partner (id),
    CONSTRAINT chk_delivery_assignment_version CHECK (version >= 0)
);

CREATE INDEX idx_delivery_assignment_partner ON delivery.assignment (partner_id);
