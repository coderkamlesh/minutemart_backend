-- Catalog extended tables: barcodes, attributes, and product compliance

CREATE TABLE catalog.sku_barcode
(
    id           UUID                     NOT NULL,
    sku_id       UUID                     NOT NULL,
    barcode      VARCHAR(64)              NOT NULL,
    barcode_type VARCHAR(32)              NOT NULL,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_catalog_sku_barcode PRIMARY KEY (id),
    CONSTRAINT uq_catalog_sku_barcode UNIQUE (barcode),
    CONSTRAINT fk_catalog_sku_barcode_sku FOREIGN KEY (sku_id)
        REFERENCES catalog.product_sku (id) ON DELETE CASCADE,
    CONSTRAINT chk_catalog_sku_barcode_type CHECK (barcode_type IN ('EAN13', 'EAN8', 'UPC_A', 'CODE128', 'INTERNAL'))
);

CREATE INDEX idx_catalog_sku_barcode_sku_id
    ON catalog.sku_barcode (sku_id);

CREATE TABLE catalog.attribute_definition
(
    id          UUID                     NOT NULL,
    category_id UUID                     NOT NULL,
    name        VARCHAR(100)             NOT NULL,
    data_type   VARCHAR(32)              NOT NULL,
    unit        VARCHAR(32),
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_catalog_attribute_definition PRIMARY KEY (id),
    CONSTRAINT uq_catalog_attr_def_category_name UNIQUE (category_id, name),
    CONSTRAINT fk_catalog_attr_def_category FOREIGN KEY (category_id)
        REFERENCES catalog.category (id) ON DELETE CASCADE,
    CONSTRAINT chk_catalog_attr_def_data_type CHECK (data_type IN ('STRING', 'NUMBER', 'BOOLEAN', 'ENUM'))
);

CREATE INDEX idx_catalog_attr_def_category_id
    ON catalog.attribute_definition (category_id);

CREATE TABLE catalog.sku_attribute
(
    id              UUID                     NOT NULL,
    sku_id          UUID                     NOT NULL,
    attribute_id    UUID                     NOT NULL,
    attribute_value VARCHAR(255)             NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_catalog_sku_attribute PRIMARY KEY (id),
    CONSTRAINT uq_catalog_sku_attribute_pair UNIQUE (sku_id, attribute_id),
    CONSTRAINT fk_catalog_sku_attribute_sku FOREIGN KEY (sku_id)
        REFERENCES catalog.product_sku (id) ON DELETE CASCADE,
    CONSTRAINT fk_catalog_sku_attribute_def FOREIGN KEY (attribute_id)
        REFERENCES catalog.attribute_definition (id) ON DELETE RESTRICT
);

CREATE INDEX idx_catalog_sku_attribute_sku_id
    ON catalog.sku_attribute (sku_id);

CREATE TABLE catalog.product_compliance
(
    id                      UUID                     NOT NULL,
    product_id              UUID                     NOT NULL,
    license_number          VARCHAR(100),
    ingredients             TEXT,
    allergens               VARCHAR(500),
    nutritional_information JSONB                    NOT NULL DEFAULT '{}'::jsonb,
    storage_instructions    VARCHAR(500),
    warnings                VARCHAR(500),
    created_at              TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at              TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_catalog_product_compliance PRIMARY KEY (id),
    CONSTRAINT uq_catalog_product_compliance_product UNIQUE (product_id),
    CONSTRAINT fk_catalog_product_compliance_product FOREIGN KEY (product_id)
        REFERENCES catalog.product (id) ON DELETE CASCADE,
    CONSTRAINT chk_catalog_compliance_nutrition_obj CHECK (jsonb_typeof(nutritional_information) = 'object')
);
