package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.events.SellerApprovedEvent;
import com.minutemart.quickcommerce.seller.internal.dto.SellerClassification;
import com.minutemart.quickcommerce.seller.internal.dto.SellerRegistrationResponse;
import com.minutemart.quickcommerce.seller.internal.entity.Seller;
import com.minutemart.quickcommerce.seller.internal.entity.SellerStatusHistory;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.enums.SellerStatus;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.SellerRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerStatusHistoryRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class SellerApprovalService {
    private final SellerRepository sellers;
    private final SellerStatusHistoryRepository history;
    private final SellerAddressService addresses;
    private final SellerChecklistPolicy checklist;
    private final SellerEligibility eligibility;
    private final ApplicationEventPublisher events;

    public SellerRegistrationResponse submit(UUID owner, long version) {
        var seller = owned(owner, version);
        seller.requireDraft();
        addresses.requireRegisteredAddressForSubmission(owner);
        var now = Instant.now();
        if (!checklist.evaluate(seller, now).canSubmit()) {
            throw new SellerException(HttpStatus.CONFLICT, SellerErrorCode.SELLER_SUBMISSION_INCOMPLETE);
        }
        seller.submit(now);
        return recordChange(seller, SellerStatus.DRAFT, owner);
    }

    public SellerRegistrationResponse reopen(UUID owner, long version) {
        var seller = owned(owner, version);
        seller.reopen(Instant.now());
        return recordChange(seller, SellerStatus.REJECTED, owner);
    }

    public SellerRegistrationResponse classify(UUID id, UUID admin, long version, SellerClassification request) {
        var seller = review(id, admin, version);
        seller.classify(admin, request.foodSupplier(), request.businessRegistrationRequired(), Instant.now());
        sellers.flush();
        return SellerRegistrationResponse.from(seller);
    }

    public SellerRegistrationResponse approve(UUID id, UUID admin, long version) {
        var seller = review(id, admin, version);
        seller.requireStatus(SellerStatus.PENDING_VERIFICATION);
        eligibility.requireCurrent(seller);
        seller.approve(admin, Instant.now());
        var response = recordChange(seller, SellerStatus.PENDING_VERIFICATION, admin);
        events.publishEvent(new SellerApprovedEvent(id, seller.getOwnerAccountId(), seller.getApprovedAt()));
        return response;
    }

    public SellerRegistrationResponse reject(UUID id, UUID admin, long version, String reason) {
        var seller = review(id, admin, version);
        seller.reject(admin, reason, Instant.now());
        return recordChange(seller, SellerStatus.PENDING_VERIFICATION, admin);
    }

    public SellerRegistrationResponse suspend(UUID id, UUID admin, long version, String reason) {
        var seller = review(id, admin, version);
        seller.suspend(admin, reason, Instant.now());
        return recordChange(seller, SellerStatus.APPROVED, admin);
    }

    public SellerRegistrationResponse reactivate(UUID id, UUID admin, long version) {
        var seller = review(id, admin, version);
        seller.requireStatus(SellerStatus.SUSPENDED);
        eligibility.requireCurrent(seller);
        seller.reactivate(admin, Instant.now());
        return recordChange(seller, SellerStatus.SUSPENDED, admin);
    }

    private Seller owned(UUID owner, long version) {
        var seller = sellers.findByOwnerForUpdate(owner).orElseThrow(SellerApprovalService::missing);
        seller.requireVersion(version);
        return seller;
    }

    private Seller review(UUID id, UUID admin, long version) {
        var seller = sellers.findByIdForUpdate(id).orElseThrow(SellerApprovalService::missing);
        seller.requireAdmin(admin);
        seller.requireVersion(version);
        return seller;
    }

    private SellerRegistrationResponse recordChange(Seller seller, SellerStatus previous, UUID actor) {
        sellers.flush();
        history.save(new SellerStatusHistory(seller, previous, actor));
        return SellerRegistrationResponse.from(seller);
    }

    private static SellerException missing() {
        return new SellerException(HttpStatus.NOT_FOUND, SellerErrorCode.SELLER_NOT_FOUND);
    }
}
