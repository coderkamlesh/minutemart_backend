package com.minutemart.quickcommerce.seller.internal.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "agreement_pdf_work", schema = "seller")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AgreementPdfWork {
    @Id @Column(name = "storage_object_id")
    private UUID storageObjectId;

    @Column(name = "agreement_id", nullable = false)
    private UUID agreementId;

    @Column(nullable = false)
    private boolean staging;

    @Column(name = "retry_at", nullable = false)
    private Instant retryAt;

    public AgreementPdfWork(UUID agreementId, UUID objectId, boolean staging, Instant retryAt) {
        this.agreementId = agreementId;
        this.storageObjectId = objectId;
        this.staging = staging;
        this.retryAt = retryAt;
    }

    public void retryAt(Instant next) {
        retryAt = next;
    }
}
