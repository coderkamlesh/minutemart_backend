package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.internal.dto.AgreementResponse;
import com.minutemart.quickcommerce.seller.internal.dto.AgreementTerms;
import com.minutemart.quickcommerce.seller.internal.entity.SellerAgreement;
import com.minutemart.quickcommerce.seller.internal.enums.AgreementStatus;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.SellerAgreementRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SellerAgreementService {
    private final AgreementAccess access;
    private final SellerAgreementRepository agreements;
    private final SellerRepository sellers;

    @Transactional
    public AgreementResponse create(UUID sellerId, UUID admin, AgreementTerms terms) {
        access.lockAdmin(sellerId, admin);
        return AgreementResponse.from(agreements.saveAndFlush(new SellerAgreement(sellerId, admin, terms, Instant.now())));
    }

    public List<AgreementResponse> history(UUID sellerId) {
        if (!sellers.existsById(sellerId)) { throw AgreementAccess.missingSeller(); }
        return agreements.findBySellerIdOrderByCreatedAtDesc(sellerId).stream().map(AgreementResponse::from).toList();
    }

    public List<AgreementResponse> ownerHistory(UUID owner) {
        return agreements.findBySellerIdAndStatusNotOrderByCreatedAtDesc(access.ownerSeller(owner), AgreementStatus.DRAFT)
                .stream().map(AgreementResponse::from).toList();
    }

    public AgreementResponse get(UUID sellerId, UUID id) {
        return AgreementResponse.from(access.get(sellerId, id, true));
    }

    public AgreementResponse ownerGet(UUID owner, UUID id) {
        return AgreementResponse.from(access.get(access.ownerSeller(owner), id, false));
    }

    @Transactional
    public AgreementResponse revise(UUID sellerId, UUID id, UUID admin, long version, AgreementTerms terms) {
        var agreement = access.editable(sellerId, id, admin, version);
        var now = Instant.now();
        access.retirePdf(agreement, now);
        agreement.revise(terms, now);
        return flush(agreement);
    }

    @Transactional
    public AgreementResponse send(UUID sellerId, UUID id, UUID admin, long version) {
        var agreement = access.editable(sellerId, id, admin, version);
        agreement.send(Instant.now());
        return flush(agreement);
    }

    @Transactional
    public AgreementResponse accept(UUID owner, UUID id, long version) {
        // Lock the seller, not just this agreement: two different offers may overlap.
        UUID sellerId = access.lockOwner(owner);
        var agreement = access.get(sellerId, id, false);
        agreement.requireVersion(version);
        if (!agreements.overlapping(sellerId, AgreementStatus.ACCEPTED,
                agreement.getEffectiveFrom(), agreement.getEffectiveUntil()).isEmpty()) {
            throw new SellerException(HttpStatus.CONFLICT, SellerErrorCode.AGREEMENT_OVERLAP);
        }
        agreement.accept(owner, Instant.now());
        return flush(agreement);
    }

    @Transactional
    public AgreementResponse reject(UUID owner, UUID id, long version, String reason) {
        var agreement = access.get(access.lockOwner(owner), id, false);
        agreement.requireVersion(version);
        agreement.reject(owner, reason, Instant.now());
        return flush(agreement);
    }

    @Transactional
    public AgreementResponse terminate(UUID sellerId, UUID id, UUID admin, long version, String reason) {
        access.lockAdmin(sellerId, admin);
        var agreement = access.get(sellerId, id, true);
        agreement.requireVersion(version);
        agreement.terminate(admin, reason, Instant.now());
        return flush(agreement);
    }

    // The caller must make its approval or purchase decision in this same transaction.
    @Transactional
    public AgreementResponse requireActive(UUID sellerId) {
        access.lock(sellerId);
        var today = SellerAgreement.businessDate(Instant.now());
        var current = agreements.overlapping(sellerId, AgreementStatus.ACCEPTED, today, today);
        if (current.size() != 1) {
            throw new SellerException(HttpStatus.CONFLICT, SellerErrorCode.AGREEMENT_REQUIRED);
        }
        return AgreementResponse.from(current.getFirst());
    }

    private AgreementResponse flush(SellerAgreement agreement) {
        agreements.flush();
        return AgreementResponse.from(agreement);
    }
}
