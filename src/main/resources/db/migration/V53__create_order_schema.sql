CREATE SCHEMA IF NOT EXISTS "order";

CREATE TABLE "order".customer_order
(
    id UUID NOT NULL,
    customer_id UUID NOT NULL,
    checkout_key VARCHAR(100) NOT NULL,
    cart_revision BIGINT NOT NULL,
    cart_id UUID NOT NULL,
    fingerprint TEXT NOT NULL,
    address_id UUID NOT NULL,
    store_id UUID NOT NULL,
    currency TEXT NOT NULL,
    subtotal NUMERIC(21,2) NOT NULL,
    discount_total NUMERIC(21,2) NOT NULL,
    delivery_fee NUMERIC(21,2) NOT NULL,
    handling_fee NUMERIC(21,2) NOT NULL,
    total NUMERIC(21,2) NOT NULL,
    quote_time TIMESTAMP WITH TIME ZONE NOT NULL,
    coverage_revision BIGINT,
    recipient_name TEXT NOT NULL,
    recipient_phone TEXT NOT NULL,
    address_line1 TEXT NOT NULL,
    address_line2 TEXT,
    landmark TEXT,
    city TEXT NOT NULL,
    state TEXT NOT NULL,
    postal_code TEXT NOT NULL,
    country_code TEXT NOT NULL,
    latitude NUMERIC,
    longitude NUMERIC,
    delivery_instructions TEXT,
    status VARCHAR(24) NOT NULL,
    reservation_id UUID,
    expires_at TIMESTAMP WITH TIME ZONE,
    next_attempt_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL,
    CONSTRAINT pk_customer_order PRIMARY KEY (id),
    CONSTRAINT uq_order_customer_key UNIQUE (customer_id, checkout_key),
    CONSTRAINT uq_order_cart_revision UNIQUE (cart_id, cart_revision),
    CONSTRAINT uq_order_reservation UNIQUE (reservation_id),
    CONSTRAINT chk_order_request CHECK (cart_revision >= 0 AND length(trim(checkout_key)) > 0
        AND fingerprint ~ '^[0-9a-f]{64}$'),
    CONSTRAINT chk_order_totals CHECK (subtotal >= discount_total AND discount_total >= 0
        AND delivery_fee >= 0 AND handling_fee >= 0 AND currency = 'INR'
        AND total = subtotal - discount_total + delivery_fee + handling_fee),
    CONSTRAINT chk_order_state CHECK (
        (reservation_id IS NULL) = (expires_at IS NULL)
        AND (status = 'RESERVING') = (next_attempt_at IS NOT NULL)
        AND ((status IN ('RESERVING', 'STOCK_UNAVAILABLE') AND reservation_id IS NULL)
          OR (status = 'AWAITING_PAYMENT' AND reservation_id IS NOT NULL)
          OR status = 'EXPIRED'))
);

CREATE INDEX idx_order_retry ON "order".customer_order (next_attempt_at) WHERE status = 'RESERVING';
CREATE INDEX idx_order_expiry ON "order".customer_order (expires_at) WHERE status = 'AWAITING_PAYMENT';

CREATE TABLE "order".order_item
(
    id UUID NOT NULL,
    order_id UUID NOT NULL,
    sku_id UUID NOT NULL,
    sku_name TEXT NOT NULL,
    product_name TEXT NOT NULL,
    pack_quantity NUMERIC NOT NULL,
    unit_of_measure TEXT NOT NULL,
    image_url TEXT,
    quantity INTEGER NOT NULL,
    base_price NUMERIC(21,2) NOT NULL,
    base_amount NUMERIC(21,2) NOT NULL,
    discount NUMERIC(21,2) NOT NULL,
    net_amount NUMERIC(21,2) NOT NULL,
    price_id UUID NOT NULL,
    price_revision BIGINT NOT NULL,
    promotion_id UUID,
    promotion_version BIGINT,
    CONSTRAINT pk_order_item PRIMARY KEY (id),
    CONSTRAINT uq_order_item_sku UNIQUE (order_id, sku_id),
    CONSTRAINT fk_order_item_order FOREIGN KEY (order_id) REFERENCES "order".customer_order (id),
    CONSTRAINT chk_order_item_quantity CHECK (quantity BETWEEN 1 AND 99 AND pack_quantity > 0),
    CONSTRAINT chk_order_item_amount CHECK (base_price >= 0 AND base_amount = base_price * quantity
        AND discount BETWEEN 0 AND base_amount AND net_amount = base_amount - discount)
);
