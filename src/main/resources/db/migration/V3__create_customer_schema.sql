-- Customer module schema and tables

CREATE SCHEMA IF NOT EXISTS customer;

CREATE TABLE customer.customer
(
    id                UUID                     NOT NULL,
    account_id        UUID                     NOT NULL,
    first_name        VARCHAR(100)             NOT NULL,
    last_name         VARCHAR(100),
    profile_image_url VARCHAR(512),
    date_of_birth     DATE                     NOT NULL,
    status            VARCHAR(32)              NOT NULL DEFAULT 'ACTIVE',
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_customer_customer PRIMARY KEY (id),
    CONSTRAINT uq_customer_account_id UNIQUE (account_id),
    CONSTRAINT chk_customer_status CHECK (status IN ('ACTIVE', 'INACTIVE', 'SUSPENDED'))
);
