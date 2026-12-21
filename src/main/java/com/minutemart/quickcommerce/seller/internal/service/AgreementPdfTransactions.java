package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.internal.dto.AgreementResponse;
import com.minutemart.quickcommerce.seller.internal.entity.AgreementPdfWork;
import com.minutemart.quickcommerce.seller.internal.entity.SellerAgreement;
import com.minutemart.quickcommerce.seller.internal.repository.AgreementPdfWorkRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerAgreementRepository;
import com.minutemart.quickcommerce.storage.api.StoredObjectReference;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class AgreementPdfTransactions {
    static final String OWNER_TYPE = "PROCUREMENT_AGREEMENT";
    private final AgreementAccess access;
    private final SellerAgreementRepository agreements;
    private final AgreementPdfWorkRepository work;

    public void authorize(UUID sellerId, UUID id, UUID admin, long version) {
        access.lockAdmin(sellerId, admin);
        var agreement = access.get(sellerId, id, true);
        agreement.requireDraft();
        agreement.requireVersion(version);
    }

    public UUID stage(UUID sellerId, UUID id, UUID admin, long version, UUID objectId) {
        authorize(sellerId, id, admin, version);
        var pending = work.findByAgreementIdAndStagingTrue(id);
        if (pending.isPresent()) {
            if (!pending.get().getStorageObjectId().equals(objectId)) { throw AgreementAccess.conflict(); }
        } else {
            work.save(new AgreementPdfWork(id, objectId, true, Instant.now()));
        }
        return objectId;
    }

    public AgreementResponse publish(UUID id, UUID objectId) {
        var agreement = locked(id);
        if (objectId.equals(agreement.getStorageObjectId())) { return AgreementResponse.from(agreement); }
        var staged = work.findByAgreementIdAndStagingTrue(id)
                .filter(row -> row.getStorageObjectId().equals(objectId)).orElseThrow(AgreementAccess::conflict);
        Instant now = Instant.now();
        access.retirePdf(agreement, now);
        agreement.attach(objectId, now);
        work.delete(staged);
        agreements.flush();
        return AgreementResponse.from(agreement);
    }

    @Transactional(readOnly = true)
    public StoredObjectReference visible(UUID actorOrSeller, UUID id, boolean admin) {
        UUID sellerId = admin ? actorOrSeller : access.ownerSeller(actorOrSeller);
        var agreement = access.get(sellerId, id, admin);
        if (agreement.getStorageObjectId() == null) { throw AgreementAccess.missing(); }
        return reference(id, agreement.getStorageObjectId());
    }

    @Transactional(readOnly = true)
    public List<AgreementPdfWork> due() {
        return work.findByRetryAtLessThanEqualOrderByRetryAtAsc(Instant.now(), PageRequest.of(0, 50));
    }

    public void complete(AgreementPdfWork item, boolean finished) {
        locked(item.getAgreementId());
        work.findById(item.getStorageObjectId()).filter(row -> row.isStaging() == item.isStaging())
                .ifPresent(row -> {
                    if (finished) { work.delete(row); }
                    else { row.retryAt(Instant.now().plus(Duration.ofMinutes(5))); }
                });
    }

    static StoredObjectReference reference(UUID id, UUID objectId) {
        return new StoredObjectReference(objectId, "seller", OWNER_TYPE, id);
    }

    private SellerAgreement locked(UUID id) {
        UUID sellerId = agreements.sellerIdOf(id);
        access.lock(sellerId);
        return access.get(sellerId, id, true);
    }
}
