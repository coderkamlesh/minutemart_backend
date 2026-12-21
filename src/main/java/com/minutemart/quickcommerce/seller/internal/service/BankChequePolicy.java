package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.internal.entity.SellerDocument;
import com.minutemart.quickcommerce.seller.internal.enums.DocumentState;
import com.minutemart.quickcommerce.seller.internal.enums.SellerDocumentType;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.SellerBankAccountRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerDocumentRepository;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/** Called under the seller row lock in the caller's transaction. */
@Component
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class BankChequePolicy {
    private final SellerDocumentRepository documents;
    private final SellerBankAccountRepository accounts;

    void requireVerified(UUID sellerId, UUID documentId, Instant now) {
        if (documents.findBySellerIdAndDocumentTypeAndState(
                sellerId, SellerDocumentType.CANCELLED_CHEQUE, DocumentState.STAGED).isPresent()) {
            throw new SellerException(HttpStatus.CONFLICT, SellerErrorCode.SELLER_BANK_CHEQUE_REQUIRED);
        }
        documents.findBySellerIdAndIdAndState(sellerId, documentId, DocumentState.ACTIVE)
                .filter(document -> document.getDocumentType() == SellerDocumentType.CANCELLED_CHEQUE)
                .filter(document -> document.verifiedAt(now))
                .orElseThrow(() -> new SellerException(HttpStatus.CONFLICT, SellerErrorCode.SELLER_BANK_CHEQUE_REQUIRED));
    }

    void onRetirement(SellerDocument document, Instant now) {
        if (document.getDocumentType() == SellerDocumentType.CANCELLED_CHEQUE) {
            accounts.findBySellerId(document.getSellerId())
                    .ifPresent(account -> account.invalidateCheque(document.getId(), now));
        }
    }
}
