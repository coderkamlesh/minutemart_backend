CREATE SCHEMA IF NOT EXISTS payment;

CREATE TABLE payment.payment (
    id UUID NOT NULL,
    order_id UUID NOT NULL,
    amount NUMERIC(21,2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_payment PRIMARY KEY (id),
    CONSTRAINT uq_payment_order UNIQUE (order_id),
    CONSTRAINT chk_payment_amount CHECK (amount >= 0 AND currency = 'INR')
);

CREATE TABLE payment.payment_attempt (
    id UUID NOT NULL,
    payment_id UUID NOT NULL,
    operation_key VARCHAR(100) NOT NULL,
    status VARCHAR(24) NOT NULL,
    provider VARCHAR(64),
    provider_reference VARCHAR(200),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_payment_attempt PRIMARY KEY (id),
    CONSTRAINT fk_payment_attempt_payment FOREIGN KEY (payment_id) REFERENCES payment.payment(id),
    CONSTRAINT uq_payment_attempt_owner UNIQUE (payment_id, id),
    CONSTRAINT uq_payment_attempt_key UNIQUE (payment_id, operation_key),
    CONSTRAINT uq_payment_attempt_provider UNIQUE (provider, provider_reference),
    CONSTRAINT chk_payment_attempt_status CHECK (status IN
        ('PENDING','UNKNOWN','FAILED','CAPTURED','NO_PAYMENT_REQUIRED')),
    CONSTRAINT chk_payment_attempt_reference CHECK (
        (provider IS NULL) = (provider_reference IS NULL)
        AND (status NOT IN ('CAPTURED','FAILED') OR provider IS NOT NULL)
        AND (status <> 'NO_PAYMENT_REQUIRED' OR provider IS NULL))
);

CREATE UNIQUE INDEX uq_payment_open_attempt ON payment.payment_attempt(payment_id)
    WHERE status IN ('PENDING','UNKNOWN');

CREATE TABLE payment.payment_webhook (
    id UUID NOT NULL,
    attempt_id UUID NOT NULL,
    provider VARCHAR(64) NOT NULL,
    event_id VARCHAR(200) NOT NULL,
    outcome VARCHAR(20) NOT NULL,
    capture_reference VARCHAR(200),
    refund_reference VARCHAR(200),
    applied BOOLEAN NOT NULL,
    primary_capture BOOLEAN NOT NULL,
    payment_id UUID NOT NULL,
    received_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_payment_webhook PRIMARY KEY (id),
    CONSTRAINT fk_payment_webhook_attempt FOREIGN KEY (payment_id, attempt_id) REFERENCES payment.payment_attempt(payment_id, id),
    CONSTRAINT uq_payment_webhook_owner UNIQUE (payment_id, id),
    CONSTRAINT uq_payment_webhook_event UNIQUE (provider, event_id),
    CONSTRAINT chk_payment_webhook_outcome CHECK (
        (outcome = 'FAILED' AND capture_reference IS NULL AND refund_reference IS NULL)
        OR (outcome = 'CAPTURED' AND capture_reference IS NOT NULL AND refund_reference IS NULL)
        OR (outcome = 'REFUNDED' AND capture_reference IS NOT NULL AND refund_reference IS NOT NULL)),
    CONSTRAINT chk_payment_webhook_primary CHECK (NOT primary_capture OR (applied AND outcome = 'CAPTURED'))
);

CREATE UNIQUE INDEX uq_payment_capture ON payment.payment_webhook(provider, capture_reference)
    WHERE applied AND outcome = 'CAPTURED';
CREATE UNIQUE INDEX uq_payment_primary ON payment.payment_webhook(payment_id) WHERE primary_capture;
CREATE INDEX idx_payment_webhook_attempt ON payment.payment_webhook(attempt_id);

CREATE TABLE payment.refund (
    id UUID NOT NULL,
    payment_id UUID NOT NULL,
    capture_id UUID NOT NULL,
    operation_key VARCHAR(240) NOT NULL,
    amount NUMERIC(21,2) NOT NULL,
    reason VARCHAR(24) NOT NULL,
    provider VARCHAR(64) NOT NULL,
    refund_reference VARCHAR(200),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    refunded_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT pk_refund PRIMARY KEY (id),
    CONSTRAINT fk_refund_capture FOREIGN KEY (payment_id, capture_id) REFERENCES payment.payment_webhook(payment_id, id),
    CONSTRAINT uq_refund_capture UNIQUE (capture_id),
    CONSTRAINT uq_refund_operation UNIQUE (payment_id, operation_key),
    CONSTRAINT uq_refund_reference UNIQUE (provider, refund_reference),
    CONSTRAINT chk_refund_amount CHECK (amount > 0),
    CONSTRAINT chk_refund_reason CHECK (reason IN ('ORDER_REQUEST','EXTRA_CAPTURE','LATE_CAPTURE')),
    CONSTRAINT chk_refund_completion CHECK ((refund_reference IS NULL) = (refunded_at IS NULL))
);
