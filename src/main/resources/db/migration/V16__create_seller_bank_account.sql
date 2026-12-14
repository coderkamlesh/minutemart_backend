CREATE TABLE seller.seller_bank_account
(
    id                       UUID                     NOT NULL,
    seller_id                UUID                     NOT NULL,
    beneficiary_name         VARCHAR(200)             NOT NULL,
    account_number_encrypted VARCHAR(64)              NOT NULL,
    account_number_last_four VARCHAR(4)               NOT NULL,
    account_type             VARCHAR(16)              NOT NULL,
    ifsc_code                VARCHAR(11)              NOT NULL,
    verification_status      VARCHAR(16)              NOT NULL,
    verified_document_id     UUID,
    reviewed_by              UUID,
    reviewed_at              TIMESTAMP WITH TIME ZONE,
    rejection_reason         VARCHAR(500),
    created_at               TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at               TIMESTAMP WITH TIME ZONE NOT NULL,
    version                  BIGINT                   NOT NULL,
    CONSTRAINT pk_seller_bank_account PRIMARY KEY (id),
    CONSTRAINT uq_seller_bank_account_seller UNIQUE (seller_id),
    CONSTRAINT fk_seller_bank_account_seller FOREIGN KEY (seller_id) REFERENCES seller.seller (id) ON DELETE CASCADE,
    CONSTRAINT fk_seller_bank_account_document FOREIGN KEY (verified_document_id) REFERENCES seller.seller_document (id),
    CONSTRAINT chk_seller_bank_beneficiary CHECK (btrim(beneficiary_name) <> ''),
    CONSTRAINT chk_seller_bank_number CHECK (account_number_last_four ~ '^[0-9]{4}$'
        AND length(account_number_encrypted) BETWEEN 48 AND 64),
    CONSTRAINT chk_seller_bank_type CHECK (account_type IN ('SAVINGS', 'CURRENT')),
    CONSTRAINT chk_seller_bank_ifsc CHECK (ifsc_code ~ '^[A-Z]{4}0[A-Z0-9]{6}$'),
    CONSTRAINT chk_seller_bank_version CHECK (version >= 0),
    CONSTRAINT chk_seller_bank_review CHECK (
        (verification_status = 'PENDING' AND verified_document_id IS NULL AND reviewed_by IS NULL
            AND reviewed_at IS NULL AND rejection_reason IS NULL)
        OR (verification_status = 'VERIFIED' AND verified_document_id IS NOT NULL AND reviewed_by IS NOT NULL
            AND reviewed_at IS NOT NULL AND rejection_reason IS NULL)
        OR (verification_status = 'REJECTED' AND verified_document_id IS NULL AND reviewed_by IS NOT NULL
            AND reviewed_at IS NOT NULL AND rejection_reason IS NOT NULL AND btrim(rejection_reason) <> ''))
);

CREATE INDEX idx_seller_bank_verified_document ON seller.seller_bank_account (verified_document_id)
    WHERE verified_document_id IS NOT NULL;
