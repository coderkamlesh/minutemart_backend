CREATE TABLE delivery.partner (
    id UUID NOT NULL,
    account_id UUID NOT NULL,
    store_id UUID NOT NULL,
    status VARCHAR(16) NOT NULL,
    changed_by UUID NOT NULL,
    changed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL,
    CONSTRAINT pk_delivery_partner PRIMARY KEY (id),
    CONSTRAINT uq_delivery_partner_account UNIQUE (account_id),
    CONSTRAINT chk_delivery_partner_status CHECK (status IN ('ACTIVE', 'SUSPENDED')),
    CONSTRAINT chk_delivery_partner_version CHECK (version >= 0)
);

CREATE INDEX idx_delivery_partner_store_id ON delivery.partner (store_id, id);
