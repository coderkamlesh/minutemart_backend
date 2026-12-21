CREATE TABLE seller.seller_address
(
    id             UUID                     NOT NULL,
    seller_id      UUID                     NOT NULL,
    address_type   VARCHAR(16)              NOT NULL,
    address_line_1 VARCHAR(255)             NOT NULL,
    address_line_2 VARCHAR(255),
    city           VARCHAR(100)             NOT NULL,
    state          VARCHAR(100)             NOT NULL,
    postal_code    VARCHAR(6)               NOT NULL,
    country_code   VARCHAR(2)               NOT NULL,
    is_default     BOOLEAN                  NOT NULL,
    created_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at     TIMESTAMP WITH TIME ZONE NOT NULL,
    version        BIGINT                   NOT NULL,
    CONSTRAINT pk_seller_address PRIMARY KEY (id),
    CONSTRAINT fk_seller_address_seller FOREIGN KEY (seller_id)
        REFERENCES seller.seller (id) ON DELETE CASCADE,
    CONSTRAINT chk_seller_address_type CHECK (address_type IN ('REGISTERED', 'BILLING', 'PICKUP', 'RETURN')),
    CONSTRAINT chk_seller_address_text CHECK (btrim(address_line_1) <> '' AND btrim(city) <> '' AND btrim(state) <> ''),
    CONSTRAINT chk_seller_address_country CHECK (country_code = 'IN'),
    CONSTRAINT chk_seller_address_pin CHECK (postal_code ~ '^[1-9][0-9]{5}$'),
    CONSTRAINT chk_seller_address_version CHECK (version >= 0),
    CONSTRAINT chk_seller_address_singleton_default CHECK (address_type NOT IN ('REGISTERED', 'BILLING') OR is_default)
);

CREATE INDEX idx_seller_address_owner_type_created
    ON seller.seller_address (seller_id, address_type, created_at, id);

-- The singleton check also makes this the uniqueness constraint for registered and billing addresses.
CREATE UNIQUE INDEX uq_seller_address_default_per_type
    ON seller.seller_address (seller_id, address_type) WHERE is_default;
