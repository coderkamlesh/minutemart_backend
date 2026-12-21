CREATE TABLE seller.seller_listing
(
    id                     UUID NOT NULL,
    seller_id              UUID NOT NULL,
    sku_id                 UUID NOT NULL,
    seller_sku_code        VARCHAR(80) NOT NULL,
    proposed_supply_price  NUMERIC(16, 2) NOT NULL,
    approved_supply_price  NUMERIC(16, 2),
    price_revision_pending BOOLEAN NOT NULL,
    currency               VARCHAR(3) NOT NULL,
    minimum_order_quantity INTEGER NOT NULL,
    lead_time_days         INTEGER NOT NULL,
    status                 VARCHAR(24) NOT NULL,
    created_by             UUID NOT NULL,
    created_by_type        VARCHAR(12) NOT NULL,
    approved_by            UUID,
    approved_at            TIMESTAMP WITH TIME ZONE,
    rejection_reason       VARCHAR(500),
    deactivation_reason    VARCHAR(500),
    created_at             TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at             TIMESTAMP WITH TIME ZONE NOT NULL,
    version                BIGINT NOT NULL,
    CONSTRAINT pk_seller_listing PRIMARY KEY (id),
    CONSTRAINT fk_seller_listing_seller FOREIGN KEY (seller_id) REFERENCES seller.seller (id),
    CONSTRAINT uq_seller_listing_sku UNIQUE (seller_id, sku_id),
    CONSTRAINT chk_listing_code CHECK (btrim(seller_sku_code) <> ''),
    CONSTRAINT chk_listing_prices CHECK (currency = 'INR' AND proposed_supply_price > 0 AND approved_supply_price > 0),
    CONSTRAINT chk_listing_terms CHECK (minimum_order_quantity > 0 AND lead_time_days >= 0 AND version >= 0),
    CONSTRAINT chk_listing_actor CHECK (created_by_type IN ('SELLER', 'ADMIN')),
    CONSTRAINT chk_listing_status CHECK (status IN ('DRAFT', 'PENDING_APPROVAL', 'ACTIVE', 'REJECTED', 'INACTIVE')),
    CONSTRAINT chk_listing_approval CHECK (
        (status IN ('ACTIVE', 'INACTIVE')) = (approved_supply_price IS NOT NULL)
        AND (approved_supply_price IS NULL) = (approved_by IS NULL)
        AND (approved_by IS NULL) = (approved_at IS NULL)),
    CONSTRAINT chk_listing_revision CHECK (NOT price_revision_pending OR
        (status = 'ACTIVE' AND proposed_supply_price <> approved_supply_price AND rejection_reason IS NULL)),
    CONSTRAINT chk_listing_rejection CHECK ((status <> 'REJECTED' OR rejection_reason IS NOT NULL)
        AND (rejection_reason IS NULL OR btrim(rejection_reason) <> '')),
    CONSTRAINT chk_listing_deactivation CHECK ((status = 'INACTIVE') = (deactivation_reason IS NOT NULL)
        AND (deactivation_reason IS NULL OR btrim(deactivation_reason) <> ''))
);

CREATE INDEX idx_listing_supplier_comparison ON seller.seller_listing (sku_id, status, approved_supply_price, id);
CREATE INDEX idx_listing_seller_history ON seller.seller_listing (seller_id, created_at DESC, id);

CREATE TABLE seller.seller_listing_history
(
    id                     UUID NOT NULL,
    listing_id             UUID NOT NULL,
    listing_version        BIGINT NOT NULL,
    action                 VARCHAR(24) NOT NULL,
    status                 VARCHAR(24) NOT NULL,
    seller_sku_code        VARCHAR(80) NOT NULL,
    proposed_supply_price  NUMERIC(16, 2) NOT NULL,
    approved_supply_price  NUMERIC(16, 2),
    currency               VARCHAR(3) NOT NULL,
    minimum_order_quantity INTEGER NOT NULL,
    lead_time_days         INTEGER NOT NULL,
    changed_by             UUID NOT NULL,
    actor_type             VARCHAR(12) NOT NULL,
    reason                 VARCHAR(500),
    created_at             TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_seller_listing_history PRIMARY KEY (id),
    CONSTRAINT fk_listing_history_listing FOREIGN KEY (listing_id) REFERENCES seller.seller_listing (id),
    CONSTRAINT uq_listing_history_version UNIQUE (listing_id, listing_version),
    CONSTRAINT chk_listing_history_actor CHECK (actor_type IN ('SELLER', 'ADMIN')),
    CONSTRAINT chk_listing_history_action CHECK (action IN ('CREATED', 'EDITED', 'SUBMITTED', 'APPROVED', 'REJECTED', 'PRICE_PROPOSED', 'PRICE_APPROVED', 'PRICE_REJECTED', 'DEACTIVATED', 'REACTIVATED')),
    CONSTRAINT chk_listing_history_status CHECK (status IN ('DRAFT', 'PENDING_APPROVAL', 'ACTIVE', 'REJECTED', 'INACTIVE')),
    CONSTRAINT chk_listing_history_terms CHECK (listing_version >= 0 AND currency = 'INR'
        AND proposed_supply_price > 0 AND approved_supply_price > 0 AND minimum_order_quantity > 0 AND lead_time_days >= 0),
    CONSTRAINT chk_listing_history_reason CHECK (
        (action IN ('REJECTED', 'PRICE_REJECTED', 'DEACTIVATED')) = (reason IS NOT NULL)
        AND (reason IS NULL OR btrim(reason) <> ''))
);
