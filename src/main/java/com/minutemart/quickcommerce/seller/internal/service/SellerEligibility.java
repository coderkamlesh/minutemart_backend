package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.internal.entity.Seller;
import com.minutemart.quickcommerce.seller.internal.enums.SellerAddressType;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.SellerAddressRepository;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SellerEligibility {
    private final SellerAddressRepository addresses;
    private final SellerDocumentService documents;
    private final SellerBankAccountService banks;
    private final SellerAgreementService agreements;

    // The caller holds the seller lock until its decision is committed.
    void requireCurrent(Seller seller) {
        seller.requireClassified();
        var id = seller.getId();
        if (addresses.findBySellerIdAndAddressTypeAndDefaultAddressTrue(id, SellerAddressType.REGISTERED).isEmpty()) {
            throw new SellerException(HttpStatus.CONFLICT, SellerErrorCode.SELLER_REGISTERED_ADDRESS_REQUIRED);
        }
        documents.requireVerifiedForApproval(id, seller.getFoodSupplier(), seller.getBusinessRegistrationRequired());
        banks.requireVerifiedForApproval(id);
        agreements.requireActive(id);
    }
}
