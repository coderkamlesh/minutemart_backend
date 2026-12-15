CREATE SCHEMA IF NOT EXISTS serviceability;

CREATE TABLE serviceability.coverage_scope
(
    id           UUID         NOT NULL,
    country_code VARCHAR(2)   NOT NULL,
    postal_code  VARCHAR(6)   NOT NULL,
    revision     BIGINT       NOT NULL DEFAULT 0,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_coverage_scope PRIMARY KEY (id),
    CONSTRAINT uq_coverage_scope_location UNIQUE (country_code, postal_code),
    CONSTRAINT chk_coverage_scope_country CHECK (country_code = 'IN'),
    CONSTRAINT chk_coverage_scope_postal CHECK (postal_code ~ '^[1-9][0-9]{5}$'),
    CONSTRAINT chk_coverage_scope_revision CHECK (revision >= 0)
);

CREATE TABLE serviceability.store_coverage
(
    id           UUID          NOT NULL,
    scope_id     UUID          NOT NULL,
    country_code VARCHAR(2)    NOT NULL,
    postal_code  VARCHAR(6)    NOT NULL,
    store_id     UUID          NOT NULL,
    priority     INTEGER       NOT NULL,
    status       VARCHAR(16)   NOT NULL,
    created_by   UUID          NOT NULL,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_by   UUID          NOT NULL,
    updated_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    version      BIGINT        NOT NULL,
    CONSTRAINT pk_store_coverage PRIMARY KEY (id),
    CONSTRAINT fk_store_coverage_scope FOREIGN KEY (scope_id)
        REFERENCES serviceability.coverage_scope (id),
    CONSTRAINT uq_store_coverage_location_store UNIQUE (country_code, postal_code, store_id),
    CONSTRAINT chk_store_coverage_country CHECK (country_code = 'IN'),
    CONSTRAINT chk_store_coverage_postal CHECK (postal_code ~ '^[1-9][0-9]{5}$'),
    CONSTRAINT chk_store_coverage_priority CHECK (priority BETWEEN 1 AND 1000),
    CONSTRAINT chk_store_coverage_status CHECK (status IN ('ACTIVE', 'INACTIVE')),
    CONSTRAINT chk_store_coverage_version CHECK (version >= 0)
);

CREATE INDEX idx_store_coverage_lookup
    ON serviceability.store_coverage (country_code, postal_code, status, priority, store_id);

CREATE INDEX idx_store_coverage_list
    ON serviceability.store_coverage (store_id, status, country_code, postal_code);
