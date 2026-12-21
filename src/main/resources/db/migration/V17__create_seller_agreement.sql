CREATE TABLE seller.seller_agreement
(
    id                       UUID NOT NULL,
    seller_id                UUID NOT NULL,
    agreement_number         VARCHAR(40) NOT NULL,
    payment_cycle_days       INTEGER NOT NULL,
    payment_due_basis        VARCHAR(32) NOT NULL,
    ownership_transfer_point VARCHAR(32) NOT NULL,
    effective_from           DATE NOT NULL,
    effective_until          DATE NOT NULL,
    storage_object_id        UUID,
    status                   VARCHAR(32) NOT NULL,
    created_by               UUID NOT NULL,
    sent_at                  TIMESTAMP WITH TIME ZONE,
    accepted_by              UUID,
    accepted_at              TIMESTAMP WITH TIME ZONE,
    rejected_by              UUID,
    rejected_at              TIMESTAMP WITH TIME ZONE,
    rejection_reason         VARCHAR(500),
    terminated_by            UUID,
    terminated_at            TIMESTAMP WITH TIME ZONE,
    termination_reason       VARCHAR(500),
    created_at               TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at               TIMESTAMP WITH TIME ZONE NOT NULL,
    version                  BIGINT NOT NULL,
    CONSTRAINT pk_seller_agreement PRIMARY KEY (id),
    CONSTRAINT fk_seller_agreement_seller FOREIGN KEY (seller_id) REFERENCES seller.seller (id),
    CONSTRAINT uq_seller_agreement_number UNIQUE (agreement_number),
    CONSTRAINT uq_seller_agreement_object UNIQUE (storage_object_id),
    CONSTRAINT chk_agreement_period CHECK (effective_from <= effective_until),
    CONSTRAINT chk_agreement_cycle CHECK (payment_cycle_days BETWEEN 0 AND 365),
    CONSTRAINT chk_agreement_basis CHECK (payment_due_basis IN ('GOODS_ACCEPTANCE', 'INVOICE_RECEIPT')),
    CONSTRAINT chk_agreement_transfer CHECK (ownership_transfer_point IN ('GOODS_ACCEPTANCE', 'GOODS_RECEIPT')),
    CONSTRAINT chk_agreement_version CHECK (version >= 0),
    CONSTRAINT chk_agreement_status CHECK (status IN ('DRAFT','PENDING_ACCEPTANCE','ACCEPTED','REJECTED','TERMINATED')),
    CONSTRAINT chk_agreement_sent CHECK ((status = 'DRAFT') = (sent_at IS NULL)
        AND (status = 'DRAFT' OR storage_object_id IS NOT NULL)),
    CONSTRAINT chk_agreement_accept CHECK ((status IN ('ACCEPTED','TERMINATED')) = (accepted_at IS NOT NULL)
        AND (accepted_at IS NULL) = (accepted_by IS NULL)),
    CONSTRAINT chk_agreement_reject CHECK ((status = 'REJECTED') = (rejected_at IS NOT NULL)
        AND (rejected_at IS NULL) = (rejected_by IS NULL)
        AND (rejected_at IS NULL) = (rejection_reason IS NULL) AND (rejection_reason IS NULL OR btrim(rejection_reason) <> '')),
    CONSTRAINT chk_agreement_terminate CHECK ((status = 'TERMINATED') = (terminated_at IS NOT NULL)
        AND (terminated_at IS NULL) = (terminated_by IS NULL)
        AND (terminated_at IS NULL) = (termination_reason IS NULL) AND (termination_reason IS NULL OR btrim(termination_reason) <> ''))
);

CREATE INDEX idx_seller_agreement_history ON seller.seller_agreement (seller_id, created_at DESC);
CREATE INDEX idx_seller_agreement_period ON seller.seller_agreement (seller_id, status, effective_from, effective_until);

-- Only in-flight uploads and retired draft PDFs need reconciliation.
CREATE TABLE seller.agreement_pdf_work
(
    storage_object_id UUID NOT NULL,
    agreement_id      UUID NOT NULL,
    staging           BOOLEAN NOT NULL,
    retry_at          TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT pk_agreement_pdf_work PRIMARY KEY (storage_object_id),
    CONSTRAINT fk_agreement_pdf_work_agreement FOREIGN KEY (agreement_id) REFERENCES seller.seller_agreement (id)
);

CREATE UNIQUE INDEX uq_agreement_pdf_staging ON seller.agreement_pdf_work (agreement_id) WHERE staging;
CREATE INDEX idx_agreement_pdf_retry ON seller.agreement_pdf_work (retry_at);
