CREATE SCHEMA IF NOT EXISTS promotion;

CREATE TABLE promotion.promotion
(
    id              UUID NOT NULL,
    store_id        UUID NOT NULL,
    sku_id          UUID NOT NULL,
    name            VARCHAR(120) NOT NULL,
    discount_type   VARCHAR(16) NOT NULL,
    discount_value  NUMERIC(12, 2) NOT NULL,
    max_discount    NUMERIC(12, 2),
    currency        VARCHAR(3) NOT NULL,
    effective_from  TIMESTAMP WITH TIME ZONE NOT NULL,
    effective_until TIMESTAMP WITH TIME ZONE,
    status          VARCHAR(16) NOT NULL,
    created_by      UUID NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_by      UUID NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    version         BIGINT NOT NULL,
    CONSTRAINT pk_promotion PRIMARY KEY (id),
    CONSTRAINT chk_promotion_name CHECK (length(btrim(name)) > 0),
    CONSTRAINT chk_promotion_discount_type CHECK (discount_type IN ('FLAT', 'PERCENTAGE')),
    CONSTRAINT chk_promotion_discount_value CHECK (discount_value > 0),
    CONSTRAINT chk_promotion_percentage CHECK (discount_type <> 'PERCENTAGE' OR discount_value <= 100),
    CONSTRAINT chk_promotion_max_discount CHECK (max_discount IS NULL OR (discount_type = 'PERCENTAGE' AND max_discount > 0)),
    CONSTRAINT chk_promotion_currency CHECK (currency = 'INR'),
    CONSTRAINT chk_promotion_interval CHECK (effective_until IS NULL OR effective_until > effective_from),
    CONSTRAINT chk_promotion_status CHECK (status IN ('ENABLED', 'DISABLED')),
    CONSTRAINT chk_promotion_version CHECK (version >= 0)
);

CREATE INDEX idx_promotion_lookup ON promotion.promotion (store_id, sku_id, status, effective_from);
CREATE INDEX idx_promotion_list ON promotion.promotion (effective_from DESC, id);

CREATE TABLE promotion.promotion_history
(
    id              UUID NOT NULL,
    promotion_id    UUID NOT NULL,
    sequence        BIGINT NOT NULL,
    action          VARCHAR(16) NOT NULL,
    name            VARCHAR(120) NOT NULL,
    discount_type   VARCHAR(16) NOT NULL,
    discount_value  NUMERIC(12, 2) NOT NULL,
    max_discount    NUMERIC(12, 2),
    currency        VARCHAR(3) NOT NULL,
    effective_from  TIMESTAMP WITH TIME ZONE NOT NULL,
    effective_until TIMESTAMP WITH TIME ZONE,
    status          VARCHAR(16) NOT NULL,
    actor_id        UUID NOT NULL,
    recorded_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_promotion_history PRIMARY KEY (id),
    CONSTRAINT fk_promotion_history_promotion FOREIGN KEY (promotion_id) REFERENCES promotion.promotion (id),
    CONSTRAINT uq_promotion_history_action UNIQUE (promotion_id, action),
    CONSTRAINT uq_promotion_history_sequence UNIQUE (promotion_id, sequence),
    CONSTRAINT chk_promotion_history_sequence CHECK (sequence > 0),
    CONSTRAINT chk_promotion_history_action CHECK (action IN ('SCHEDULED', 'ENDED', 'DISABLED')),
    CONSTRAINT chk_promotion_history_name CHECK (length(btrim(name)) > 0),
    CONSTRAINT chk_promotion_history_discount_type CHECK (discount_type IN ('FLAT', 'PERCENTAGE')),
    CONSTRAINT chk_promotion_history_discount_value CHECK (discount_value > 0),
    CONSTRAINT chk_promotion_history_max_discount CHECK (max_discount IS NULL OR (discount_type = 'PERCENTAGE' AND max_discount > 0)),
    CONSTRAINT chk_promotion_history_currency CHECK (currency = 'INR'),
    CONSTRAINT chk_promotion_history_interval CHECK (effective_until IS NULL OR effective_until > effective_from),
    CONSTRAINT chk_promotion_history_status CHECK (status IN ('ENABLED', 'DISABLED'))
);
