CREATE TABLE store.store_assortment
(
    id                  UUID NOT NULL,
    store_id            UUID NOT NULL,
    sku_id              UUID NOT NULL,
    is_listed           BOOLEAN NOT NULL,
    reorder_level       BIGINT NOT NULL,
    maximum_stock_level BIGINT NOT NULL,
    created_by          UUID NOT NULL,
    updated_by          UUID NOT NULL,
    created_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    version             BIGINT NOT NULL,
    CONSTRAINT pk_store_assortment PRIMARY KEY (id),
    CONSTRAINT fk_store_assortment_store FOREIGN KEY (store_id) REFERENCES store.dark_store (id),
    CONSTRAINT uq_store_assortment_sku UNIQUE (store_id, sku_id),
    CONSTRAINT chk_store_assortment_levels CHECK (reorder_level >= 0 AND maximum_stock_level >= 0
        AND (NOT is_listed OR reorder_level < maximum_stock_level)),
    CONSTRAINT chk_store_assortment_version CHECK (version >= 0)
);

CREATE INDEX idx_store_assortment_roster ON store.store_assortment (store_id, created_at DESC, id);
