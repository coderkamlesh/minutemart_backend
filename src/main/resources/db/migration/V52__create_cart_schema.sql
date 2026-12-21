CREATE SCHEMA IF NOT EXISTS cart;

CREATE TABLE cart.cart
(
    id          UUID NOT NULL,
    customer_id UUID NOT NULL,
    address_id  UUID NOT NULL,
    store_id    UUID NOT NULL,
    status      VARCHAR(16) NOT NULL,
    expires_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    version     BIGINT NOT NULL,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_cart PRIMARY KEY (id),
    CONSTRAINT chk_cart_status CHECK (status IN ('ACTIVE', 'COMPLETED', 'EXPIRED')),
    CONSTRAINT chk_cart_version CHECK (version >= 0)
);

CREATE UNIQUE INDEX uq_cart_active_customer ON cart.cart (customer_id) WHERE status = 'ACTIVE';
CREATE INDEX idx_cart_customer_status ON cart.cart (customer_id, status);

CREATE TABLE cart.cart_item
(
    id         UUID NOT NULL,
    cart_id    UUID NOT NULL,
    sku_id     UUID NOT NULL,
    quantity   INTEGER NOT NULL,
    added_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_cart_item PRIMARY KEY (id),
    CONSTRAINT fk_cart_item_cart FOREIGN KEY (cart_id) REFERENCES cart.cart (id),
    CONSTRAINT uq_cart_item_cart_sku UNIQUE (cart_id, sku_id),
    CONSTRAINT chk_cart_item_quantity CHECK (quantity BETWEEN 1 AND 99)
);

CREATE INDEX idx_cart_item_cart ON cart.cart_item (cart_id, added_at, sku_id);
