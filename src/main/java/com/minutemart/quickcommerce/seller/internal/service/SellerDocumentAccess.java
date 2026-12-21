package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.internal.entity.Seller;
import com.minutemart.quickcommerce.seller.internal.entity.SellerDocument;
import com.minutemart.quickcommerce.seller.internal.enums.DocumentState;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.SellerDocumentRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerRepository;
import jakarta.persistence.EntityManager;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SellerDocumentAccess {
    private final SellerRepository sellers;
    private final SellerDocumentRepository documents;
    private final EntityManager entities;

    Seller owner(UUID accountId) {
        return sellers.findByOwnerAccountId(accountId).orElseThrow(SellerDocumentAccess::missingSeller);
    }

    Seller lock(UUID sellerId) {
        Seller seller = sellers.findByIdForUpdate(sellerId).orElseThrow(SellerDocumentAccess::missingSeller);
        entities.refresh(seller);
        return seller;
    }

    Seller lockDraft(UUID accountId) {
        Seller seller = sellers.findByOwnerForUpdate(accountId).orElseThrow(SellerDocumentAccess::missingSeller);
        entities.refresh(seller);
        seller.requireDraft();
        return seller;
    }

    SellerDocument active(UUID sellerId, UUID documentId) {
        return documents.findBySellerIdAndIdAndState(sellerId, documentId, DocumentState.ACTIVE)
                .orElseThrow(() -> new SellerException(HttpStatus.NOT_FOUND, SellerErrorCode.SELLER_DOCUMENT_NOT_FOUND));
    }

    static SellerException missingSeller() {
        return new SellerException(HttpStatus.NOT_FOUND, SellerErrorCode.SELLER_NOT_FOUND);
    }

    static SellerException conflict() {
        return new SellerException(HttpStatus.CONFLICT, SellerErrorCode.SELLER_DOCUMENT_CONFLICT);
    }
}
