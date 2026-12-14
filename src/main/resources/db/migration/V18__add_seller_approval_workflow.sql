ALTER TABLE seller.seller
    ADD COLUMN food_supplier BOOLEAN,
    ADD COLUMN business_registration_required BOOLEAN,
    ADD COLUMN rejected_by UUID,
    ADD COLUMN rejected_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN suspended_by UUID,
    ADD COLUMN suspended_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN suspension_reason VARCHAR(500),
    ADD COLUMN reactivated_by UUID,
    ADD COLUMN reactivated_at TIMESTAMP WITH TIME ZONE,
    ADD CONSTRAINT chk_seller_classification CHECK (
        (food_supplier IS NULL) = (business_registration_required IS NULL)),
    ADD CONSTRAINT chk_seller_submission CHECK (status = 'DRAFT' OR submitted_at IS NOT NULL),
    ADD CONSTRAINT chk_seller_approval CHECK (status NOT IN ('APPROVED', 'SUSPENDED')
        OR (approved_at IS NOT NULL AND approved_by IS NOT NULL AND approved_by <> owner_account_id
            AND food_supplier IS NOT NULL)),
    ADD CONSTRAINT chk_seller_rejection CHECK (status <> 'REJECTED'
        OR (rejected_by IS NOT NULL AND rejected_at IS NOT NULL AND rejection_reason IS NOT NULL
            AND btrim(rejection_reason) <> '')),
    ADD CONSTRAINT chk_seller_suspension CHECK (status <> 'SUSPENDED'
        OR (suspended_by IS NOT NULL AND suspended_at IS NOT NULL AND suspension_reason IS NOT NULL
            AND btrim(suspension_reason) <> ''));

CREATE INDEX idx_seller_review_queue ON seller.seller (status, created_at DESC, id);

CREATE TABLE seller.seller_status_history
(
    id              UUID NOT NULL,
    seller_id       UUID NOT NULL,
    previous_status VARCHAR(32) NOT NULL,
    new_status      VARCHAR(32) NOT NULL,
    changed_by      UUID NOT NULL,
    reason          VARCHAR(500),
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    seller_version  BIGINT NOT NULL,
    CONSTRAINT pk_seller_status_history PRIMARY KEY (id),
    CONSTRAINT fk_seller_status_history_seller FOREIGN KEY (seller_id) REFERENCES seller.seller (id),
    CONSTRAINT uq_seller_status_history_version UNIQUE (seller_id, seller_version),
    CONSTRAINT chk_seller_status_history_transition CHECK (
        (previous_status = 'DRAFT' AND new_status = 'PENDING_VERIFICATION')
        OR (previous_status = 'PENDING_VERIFICATION' AND new_status IN ('APPROVED', 'REJECTED'))
        OR (previous_status = 'REJECTED' AND new_status = 'DRAFT')
        OR (previous_status = 'APPROVED' AND new_status = 'SUSPENDED')
        OR (previous_status = 'SUSPENDED' AND new_status = 'APPROVED')),
    CONSTRAINT chk_seller_status_history_reason CHECK (
        (new_status IN ('REJECTED', 'SUSPENDED')) = (reason IS NOT NULL)
        AND (reason IS NULL OR btrim(reason) <> ''))
);
