package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.internal.entity.AgreementPdfWork;
import com.minutemart.quickcommerce.seller.internal.entity.SellerAgreement;
import com.minutemart.quickcommerce.seller.internal.enums.AgreementStatus;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.AgreementPdfWorkRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerAgreementRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class AgreementAccess {
    private final SellerRepository sellers;
    private final SellerAgreementRepository agreements;
    private final AgreementPdfWorkRepository work;

    UUID ownerSeller(UUID owner) {
        return sellers.findByOwnerAccountId(owner).orElseThrow(AgreementAccess::missingSeller).getId();
    }

    UUID lockOwner(UUID owner) {
        return sellers.findByOwnerForUpdate(owner).orElseThrow(AgreementAccess::missingSeller).getId();
    }

    void lockAdmin(UUID sellerId, UUID admin) {
        var seller = sellers.findByIdForUpdate(sellerId).orElseThrow(AgreementAccess::missingSeller);
        if (seller.getOwnerAccountId().equals(admin)) {
            throw new SellerException(HttpStatus.FORBIDDEN, SellerErrorCode.AGREEMENT_SELF_REVIEW);
        }
    }

    void lock(UUID sellerId) {
        sellers.findByIdForUpdate(sellerId).orElseThrow(AgreementAccess::missingSeller);
    }

    SellerAgreement get(UUID sellerId, UUID id, boolean includeDraft) {
        return agreements.findBySellerIdAndId(sellerId, id)
                .filter(a -> includeDraft || a.getStatus() != AgreementStatus.DRAFT)
                .orElseThrow(AgreementAccess::missing);
    }

    SellerAgreement editable(UUID sellerId, UUID id, UUID admin, long version) {
        lockAdmin(sellerId, admin);
        var agreement = get(sellerId, id, true);
        agreement.requireVersion(version);
        agreement.requireDraft();
        if (work.findByAgreementIdAndStagingTrue(id).isPresent()) { throw conflict(); }
        return agreement;
    }

    void retirePdf(SellerAgreement agreement, Instant now) {
        if (agreement.getStorageObjectId() != null) {
            work.save(new AgreementPdfWork(agreement.getId(), agreement.getStorageObjectId(), false, now));
        }
    }

    static SellerException missingSeller() {
        return new SellerException(HttpStatus.NOT_FOUND, SellerErrorCode.SELLER_NOT_FOUND);
    }

    static SellerException missing() {
        return new SellerException(HttpStatus.NOT_FOUND, SellerErrorCode.AGREEMENT_NOT_FOUND);
    }

    static SellerException conflict() {
        return new SellerException(HttpStatus.CONFLICT, SellerErrorCode.AGREEMENT_CONFLICT);
    }
}
