CREATE SCHEMA IF NOT EXISTS pricing;

CREATE TABLE pricing.price_scope
(
    id         UUID NOT NULL,
    store_id   UUID NOT NULL,
    sku_id     UUID NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_price_scope PRIMARY KEY (id),
    CONSTRAINT uq_price_scope_store_sku UNIQUE (store_id, sku_id),
    CONSTRAINT uq_price_scope_key UNIQUE (id, store_id, sku_id)
);

CREATE TABLE pricing.sku_price
(
    id              UUID NOT NULL,
    scope_id        UUID NOT NULL,
    store_id        UUID NOT NULL,
    sku_id          UUID NOT NULL,
    revision        BIGINT NOT NULL,
    amount          NUMERIC(12, 2) NOT NULL,
    currency        VARCHAR(3) NOT NULL,
    effective_from  TIMESTAMP WITH TIME ZONE NOT NULL,
    effective_until TIMESTAMP WITH TIME ZONE,
    created_by      UUID NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_by      UUID NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    version         BIGINT NOT NULL,
    CONSTRAINT pk_sku_price PRIMARY KEY (id),
    CONSTRAINT fk_sku_price_scope FOREIGN KEY (scope_id, store_id, sku_id)
        REFERENCES pricing.price_scope (id, store_id, sku_id),
    CONSTRAINT uq_sku_price_revision UNIQUE (store_id, sku_id, revision),
    CONSTRAINT chk_sku_price_revision CHECK (revision > 0),
    CONSTRAINT chk_sku_price_amount CHECK (amount > 0),
    CONSTRAINT chk_sku_price_currency CHECK (currency = 'INR'),
    CONSTRAINT chk_sku_price_interval CHECK (effective_until IS NULL OR effective_until > effective_from),
    CONSTRAINT chk_sku_price_version CHECK (version >= 0)
);

CREATE INDEX idx_sku_price_lookup ON pricing.sku_price (store_id, sku_id, effective_from);
CREATE INDEX idx_sku_price_list ON pricing.sku_price (effective_from DESC, id);

CREATE TABLE pricing.sku_price_history
(
    id              UUID NOT NULL,
    price_id        UUID NOT NULL,
    revision        BIGINT NOT NULL,
    action          VARCHAR(16) NOT NULL,
    amount          NUMERIC(12, 2) NOT NULL,
    currency        VARCHAR(3) NOT NULL,
    effective_from  TIMESTAMP WITH TIME ZONE NOT NULL,
    effective_until TIMESTAMP WITH TIME ZONE,
    actor_id        UUID NOT NULL,
    recorded_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_sku_price_history PRIMARY KEY (id),
    CONSTRAINT fk_sku_price_history_price FOREIGN KEY (price_id) REFERENCES pricing.sku_price (id),
    CONSTRAINT uq_sku_price_history_action UNIQUE (price_id, action),
    CONSTRAINT chk_sku_price_history_revision CHECK (revision > 0),
    CONSTRAINT chk_sku_price_history_action CHECK (action IN ('SCHEDULED', 'ENDED')),
    CONSTRAINT chk_sku_price_history_amount CHECK (amount > 0 AND currency = 'INR'),
    CONSTRAINT chk_sku_price_history_interval CHECK (effective_until IS NULL OR effective_until > effective_from)
);
