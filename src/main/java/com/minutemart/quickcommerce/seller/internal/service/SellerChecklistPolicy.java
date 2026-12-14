package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.internal.dto.SellerChecklist;
import com.minutemart.quickcommerce.seller.internal.entity.Seller;
import com.minutemart.quickcommerce.seller.internal.entity.SellerAgreement;
import com.minutemart.quickcommerce.seller.internal.entity.SellerBankAccount;
import com.minutemart.quickcommerce.seller.internal.entity.SellerDocument;
import com.minutemart.quickcommerce.seller.internal.enums.AgreementStatus;
import com.minutemart.quickcommerce.seller.internal.enums.BankVerificationStatus;
import com.minutemart.quickcommerce.seller.internal.enums.DocumentState;
import com.minutemart.quickcommerce.seller.internal.enums.DocumentVerificationStatus;
import com.minutemart.quickcommerce.seller.internal.enums.SellerAddressType;
import com.minutemart.quickcommerce.seller.internal.enums.SellerDocumentType;
import com.minutemart.quickcommerce.seller.internal.enums.SellerStatus;
import com.minutemart.quickcommerce.seller.internal.repository.SellerAddressRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerAgreementRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerBankAccountRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerDocumentRepository;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SellerChecklistPolicy {
    private final SellerAddressRepository addresses;
    private final SellerDocumentRepository documents;
    private final SellerBankAccountRepository accounts;
    private final SellerAgreementRepository agreements;

    SellerChecklist evaluate(Seller seller, Instant now) {
        var id = seller.getId();
        boolean registered = addresses.findBySellerIdAndAddressTypeAndDefaultAddressTrue(
                id, SellerAddressType.REGISTERED).isPresent();
        var today = SellerAgreement.businessDate(now);
        return evaluate(seller, now, registered, accounts.findBySellerId(id),
                documents.findBySellerIdAndStateOrderByDocumentType(id, DocumentState.ACTIVE),
                !documents.findBySellerIdAndStateOrderByDocumentType(id, DocumentState.STAGED).isEmpty(),
                agreements.overlapping(id, AgreementStatus.ACCEPTED, today, today).size() == 1);
    }

    static SellerChecklist evaluate(Seller seller, Instant now, boolean registered, Optional<SellerBankAccount> bank,
            List<SellerDocument> active, boolean uploading, boolean agreement) {
        var id = seller.getId();
        var required = SellerDocumentPolicy.required(seller, Boolean.TRUE.equals(seller.getFoodSupplier()),
                Boolean.TRUE.equals(seller.getBusinessRegistrationRequired()));
        required.add(SellerDocumentType.CANCELLED_CHEQUE);
        var missing = required.clone();
        var pending = EnumSet.noneOf(SellerDocumentType.class);
        boolean bankSubmitted = bank.filter(a -> a.getVerificationStatus() != BankVerificationStatus.REJECTED).isPresent();
        boolean bankVerified = false;
        for (var doc : active) {
            var type = doc.getDocumentType();
            if (!required.contains(type) || doc.expired(now)
                    || doc.getVerificationStatus() == DocumentVerificationStatus.REJECTED
                    || !SellerDocumentPolicy.matches(seller, type, doc.getDocumentNumber(), doc.getExpiresAt())) {
                continue;
            }
            missing.remove(type);
            if (!doc.verifiedAt(now)) {
                pending.add(type);
            } else if (type == SellerDocumentType.CANCELLED_CHEQUE) {
                bankVerified = bank.filter(a -> a.getVerificationStatus() == BankVerificationStatus.VERIFIED)
                        .filter(a -> doc.getId().equals(a.getVerifiedDocumentId())).isPresent();
            }
        }
        boolean submitted = registered && missing.isEmpty() && !uploading && bankSubmitted;
        boolean classified = seller.getFoodSupplier() != null && seller.getBusinessRegistrationRequired() != null;
        boolean verified = submitted && classified && pending.isEmpty() && bankVerified && agreement;
        var status = seller.getStatus();
        return SellerChecklist.builder()
                .sellerId(id).status(status).version(seller.getVersion())
                .classified(classified).foodSupplier(seller.getFoodSupplier())
                .businessRegistrationRequired(seller.getBusinessRegistrationRequired())
                .registeredAddress(registered).missingOrInvalidDocuments(Set.copyOf(missing))
                .pendingDocuments(Set.copyOf(pending)).uploadPending(uploading)
                .bankSubmitted(bankSubmitted).bankVerified(bankVerified).activeAgreement(agreement)
                .canSubmit(status == SellerStatus.DRAFT && submitted)
                .canApprove(status == SellerStatus.PENDING_VERIFICATION && verified)
                .canReactivate(status == SellerStatus.SUSPENDED && verified)
                .tradingEligible(status == SellerStatus.APPROVED && verified).build();
    }
}
