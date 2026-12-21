CREATE SCHEMA IF NOT EXISTS seller;

CREATE TABLE seller.seller
(
    id               UUID                     NOT NULL,
    owner_account_id UUID                     NOT NULL,
    seller_code      VARCHAR(36)              NOT NULL,
    legal_name       VARCHAR(200)             NOT NULL,
    display_name     VARCHAR(120)             NOT NULL,
    seller_type      VARCHAR(32)              NOT NULL,
    gst_number       VARCHAR(15),
    pan_number       VARCHAR(10),
    contact_email    VARCHAR(254),
    contact_phone    VARCHAR(16),
    status           VARCHAR(32)              NOT NULL,
    submitted_at     TIMESTAMP WITH TIME ZONE,
    approved_by      UUID,
    approved_at      TIMESTAMP WITH TIME ZONE,
    rejection_reason VARCHAR(500),
    created_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at       TIMESTAMP WITH TIME ZONE NOT NULL,
    version          BIGINT                   NOT NULL,
    CONSTRAINT pk_seller PRIMARY KEY (id),
    CONSTRAINT uq_seller_owner_account_id UNIQUE (owner_account_id),
    CONSTRAINT uq_seller_code UNIQUE (seller_code),
    CONSTRAINT chk_seller_names CHECK (btrim(legal_name) <> '' AND btrim(display_name) <> ''),
    CONSTRAINT chk_seller_type CHECK (seller_type IN ('MANUFACTURER', 'DISTRIBUTOR', 'WHOLESALER', 'FARMER')),
    CONSTRAINT chk_seller_status CHECK (status IN ('DRAFT', 'PENDING_VERIFICATION', 'APPROVED', 'REJECTED', 'SUSPENDED')),
    CONSTRAINT chk_seller_pan CHECK (pan_number ~ '^[A-Z]{5}[0-9]{4}[A-Z]$'),
    CONSTRAINT chk_seller_gst CHECK (gst_number ~ '^[0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][0-9A-Z]Z[0-9A-Z]$'),
    CONSTRAINT chk_seller_tax_identity CHECK (substring(gst_number FROM 3 FOR 10) = pan_number),
    CONSTRAINT chk_seller_contact_phone CHECK (contact_phone ~ '^[+]?[1-9][0-9]{9,14}$'),
    CONSTRAINT chk_seller_version CHECK (version >= 0)
);
