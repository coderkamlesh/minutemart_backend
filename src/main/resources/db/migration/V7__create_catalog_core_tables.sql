-- Catalog core module schema and tables

CREATE SCHEMA IF NOT EXISTS catalog;

CREATE TABLE catalog.category
(
    id            UUID                     NOT NULL,
    parent_id     UUID,
    name          VARCHAR(120)             NOT NULL,
    slug          VARCHAR(140)             NOT NULL,
    description   VARCHAR(500),
    image_url     VARCHAR(512),
    display_order INTEGER                  NOT NULL DEFAULT 0,
    status        VARCHAR(32)              NOT NULL DEFAULT 'ACTIVE',
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_catalog_category PRIMARY KEY (id),
    CONSTRAINT uq_catalog_category_slug UNIQUE (slug),
    CONSTRAINT fk_catalog_category_parent FOREIGN KEY (parent_id)
        REFERENCES catalog.category (id) ON DELETE RESTRICT,
    CONSTRAINT chk_catalog_category_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE INDEX idx_catalog_category_parent_id
    ON catalog.category (parent_id);

CREATE TABLE catalog.brand
(
    id         UUID                     NOT NULL,
    name       VARCHAR(120)             NOT NULL,
    slug       VARCHAR(140)             NOT NULL,
    logo_url   VARCHAR(512),
    status     VARCHAR(32)              NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_catalog_brand PRIMARY KEY (id),
    CONSTRAINT uq_catalog_brand_slug UNIQUE (slug),
    CONSTRAINT chk_catalog_brand_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE TABLE catalog.product
(
    id                UUID                     NOT NULL,
    category_id       UUID                     NOT NULL,
    brand_id          UUID,
    name              VARCHAR(200)             NOT NULL,
    slug              VARCHAR(220)             NOT NULL,
    description       TEXT,
    product_type      VARCHAR(32)              NOT NULL DEFAULT 'PHYSICAL',
    manufacturer      VARCHAR(150),
    country_of_origin VARCHAR(2)               NOT NULL DEFAULT 'IN',
    tax_category_id   UUID,
    status            VARCHAR(32)              NOT NULL DEFAULT 'ACTIVE',
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at        TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_catalog_product PRIMARY KEY (id),
    CONSTRAINT uq_catalog_product_slug UNIQUE (slug),
    CONSTRAINT fk_catalog_product_category FOREIGN KEY (category_id)
        REFERENCES catalog.category (id) ON DELETE RESTRICT,
    CONSTRAINT fk_catalog_product_brand FOREIGN KEY (brand_id)
        REFERENCES catalog.brand (id) ON DELETE RESTRICT,
    CONSTRAINT chk_catalog_product_type CHECK (product_type IN ('PHYSICAL', 'FRESH', 'FROZEN', 'BUNDLE')),
    CONSTRAINT chk_catalog_product_country_of_origin CHECK (country_of_origin ~ '^[A-Z]{2}$'),
    CONSTRAINT chk_catalog_product_status CHECK (status IN ('DRAFT', 'ACTIVE', 'INACTIVE', 'DISCONTINUED'))
);

CREATE INDEX idx_catalog_product_category_id
    ON catalog.product (category_id);

CREATE INDEX idx_catalog_product_brand_id
    ON catalog.product (brand_id);

CREATE INDEX idx_catalog_product_status
    ON catalog.product (status);

CREATE TABLE catalog.product_sku
(
    id              UUID                     NOT NULL,
    product_id      UUID                     NOT NULL,
    sku_code        VARCHAR(64)              NOT NULL,
    name            VARCHAR(200)             NOT NULL,
    pack_quantity   NUMERIC(10, 3)           NOT NULL,
    unit_of_measure VARCHAR(16)              NOT NULL,
    net_weight      NUMERIC(10, 3),
    gross_weight    NUMERIC(10, 3),
    shelf_life_days INTEGER,
    storage_type    VARCHAR(32)              NOT NULL DEFAULT 'AMBIENT',
    is_perishable   BOOLEAN                  NOT NULL DEFAULT FALSE,
    status          VARCHAR(32)              NOT NULL DEFAULT 'ACTIVE',
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_catalog_product_sku PRIMARY KEY (id),
    CONSTRAINT uq_catalog_sku_code UNIQUE (sku_code),
    CONSTRAINT fk_catalog_sku_product FOREIGN KEY (product_id)
        REFERENCES catalog.product (id) ON DELETE CASCADE,
    CONSTRAINT chk_catalog_sku_pack_quantity CHECK (pack_quantity > 0),
    CONSTRAINT chk_catalog_sku_uom CHECK (unit_of_measure IN ('G', 'KG', 'ML', 'L', 'PIECE', 'PACK', 'DOZEN')),
    CONSTRAINT chk_catalog_sku_net_weight CHECK (net_weight IS NULL OR net_weight > 0),
    CONSTRAINT chk_catalog_sku_gross_weight CHECK (gross_weight IS NULL OR gross_weight > 0),
    CONSTRAINT chk_catalog_sku_shelf_life CHECK (shelf_life_days IS NULL OR shelf_life_days > 0),
    CONSTRAINT chk_catalog_sku_storage_type CHECK (storage_type IN ('AMBIENT', 'CHILLED', 'FROZEN', 'DRY')),
    CONSTRAINT chk_catalog_sku_status CHECK (status IN ('ACTIVE', 'INACTIVE', 'DISCONTINUED'))
);

CREATE INDEX idx_catalog_sku_product_id
    ON catalog.product_sku (product_id);

CREATE INDEX idx_catalog_sku_status
    ON catalog.product_sku (status);

CREATE TABLE catalog.sku_image
(
    id            UUID                     NOT NULL,
    sku_id        UUID                     NOT NULL,
    image_url     VARCHAR(512)             NOT NULL,
    alt_text      VARCHAR(255),
    display_order INTEGER                  NOT NULL DEFAULT 0,
    is_primary    BOOLEAN                  NOT NULL DEFAULT FALSE,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at    TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_catalog_sku_image PRIMARY KEY (id),
    CONSTRAINT fk_catalog_sku_image_sku FOREIGN KEY (sku_id)
        REFERENCES catalog.product_sku (id) ON DELETE CASCADE
);

CREATE INDEX idx_catalog_sku_image_sku_id
    ON catalog.sku_image (sku_id);

CREATE UNIQUE INDEX uq_catalog_sku_image_primary_per_sku
    ON catalog.sku_image (sku_id)
    WHERE is_primary = TRUE;
