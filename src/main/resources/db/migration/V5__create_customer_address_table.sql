-- Customer delivery address table

CREATE TABLE customer.customer_address
(
    id                    UUID                     NOT NULL,
    customer_id           UUID                     NOT NULL,
    label                 VARCHAR(32)              NOT NULL,
    custom_label          VARCHAR(50),
    recipient_name        VARCHAR(100)             NOT NULL,
    recipient_phone       VARCHAR(16)              NOT NULL,
    address_line_1        VARCHAR(255)             NOT NULL,
    address_line_2        VARCHAR(255),
    landmark              VARCHAR(255),
    city                  VARCHAR(100)             NOT NULL,
    state                 VARCHAR(100)             NOT NULL,
    postal_code           VARCHAR(12)              NOT NULL,
    country_code          VARCHAR(2)               NOT NULL DEFAULT 'IN',
    latitude              NUMERIC(9, 6)            NOT NULL,
    longitude             NUMERIC(9, 6)            NOT NULL,
    delivery_instructions VARCHAR(500),
    is_default            BOOLEAN                  NOT NULL DEFAULT FALSE,
    created_at            TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at            TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_customer_address PRIMARY KEY (id),
    CONSTRAINT fk_customer_address_customer FOREIGN KEY (customer_id)
        REFERENCES customer.customer (id) ON DELETE CASCADE,
    CONSTRAINT chk_customer_address_label CHECK (label IN ('HOME', 'WORK', 'OTHER')),
    CONSTRAINT chk_customer_address_custom_label CHECK (custom_label IS NULL OR label = 'OTHER'),
    CONSTRAINT chk_customer_address_country_code CHECK (country_code ~ '^[A-Z]{2}$'),
    CONSTRAINT chk_customer_address_latitude CHECK (latitude >= -90 AND latitude <= 90),
    CONSTRAINT chk_customer_address_longitude CHECK (longitude >= -180 AND longitude <= 180)
);

CREATE INDEX idx_customer_address_customer_id
    ON customer.customer_address (customer_id);

CREATE UNIQUE INDEX uq_customer_address_default_per_customer
    ON customer.customer_address (customer_id)
    WHERE is_default = TRUE;
