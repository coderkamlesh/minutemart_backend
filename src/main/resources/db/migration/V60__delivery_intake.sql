CREATE SCHEMA IF NOT EXISTS delivery;

CREATE TABLE delivery.package_intake (
    package_id UUID NOT NULL,
    order_id UUID NOT NULL,
    store_id UUID NOT NULL,
    total_packs BIGINT NOT NULL,
    received_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_package_intake PRIMARY KEY (package_id),
    CONSTRAINT uq_package_intake_order UNIQUE (order_id),
    CONSTRAINT chk_package_intake_total CHECK (total_packs > 0)
);
