package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.internal.dto.SellerDocumentResponse;
import com.minutemart.quickcommerce.seller.internal.entity.Seller;
import com.minutemart.quickcommerce.seller.internal.entity.SellerDocument;
import com.minutemart.quickcommerce.seller.internal.enums.DocumentState;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.enums.SellerStatus;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.SellerDocumentRepository;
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
public class SellerDocumentService {
    private final SellerDocumentAccess access;
    private final BankChequePolicy bankCheques;
    private final SellerDocumentRepository documents;
    private final SellerRepository sellers;

    public UUID sellerId(UUID owner) {
        return access.owner(owner).getId();
    }

    public List<SellerDocumentResponse> list(UUID sellerId) {
        if (!sellers.existsById(sellerId)) { throw SellerDocumentAccess.missingSeller(); }
        return active(sellerId).stream().map(SellerDocumentResponse::from).toList();
    }

    public SellerDocumentResponse get(UUID sellerId, UUID documentId) {
        return SellerDocumentResponse.from(access.active(sellerId, documentId));
    }

    @Transactional
    public void delete(UUID owner, UUID documentId) {
        Seller seller = access.lockDraft(owner);
        var current = access.active(seller.getId(), documentId);
        Instant now = Instant.now();
        documents.findBySellerIdAndDocumentTypeAndState(seller.getId(), current.getDocumentType(), DocumentState.STAGED)
                .ifPresent(replacement -> replacement.retire(now));
        bankCheques.onRetirement(current, now);
        current.retire(now);
    }

    @Transactional
    public SellerDocumentResponse verify(UUID sellerId, UUID documentId, UUID reviewer) {
        Seller seller = lockForReview(sellerId, reviewer);
        var document = pendingReview(sellerId, documentId);
        if (!SellerDocumentPolicy.matches(seller, document.getDocumentType(),
                document.getDocumentNumber(), document.getExpiresAt())) {
            throw new SellerException(HttpStatus.CONFLICT, SellerErrorCode.SELLER_DOCUMENT_METADATA_INVALID);
        }
        document.verify(reviewer, Instant.now());
        return SellerDocumentResponse.from(document);
    }

    @Transactional
    public SellerDocumentResponse reject(UUID sellerId, UUID documentId, UUID reviewer, String reason) {
        lockForReview(sellerId, reviewer);
        var document = pendingReview(sellerId, documentId);
        document.reject(reviewer, reason, Instant.now());
        return SellerDocumentResponse.from(document);
    }

    @Transactional
    public void requireVerifiedForApproval(UUID sellerId, boolean foodSupplier, boolean businessRegistrationRequired) {
        Seller seller = access.lock(sellerId);
        if (!documents.findBySellerIdAndStateOrderByDocumentType(sellerId, DocumentState.STAGED).isEmpty()) {
            throw SellerDocumentAccess.conflict();
        }
        SellerDocumentPolicy.requireVerified(seller, active(sellerId), foodSupplier,
                businessRegistrationRequired, Instant.now());
    }

    private List<SellerDocument> active(UUID sellerId) {
        return documents.findBySellerIdAndStateOrderByDocumentType(sellerId, DocumentState.ACTIVE);
    }

    private Seller lockForReview(UUID sellerId, UUID reviewer) {
        Seller seller = access.lock(sellerId);
        if (seller.getOwnerAccountId().equals(reviewer)) {
            throw new SellerException(HttpStatus.FORBIDDEN, SellerErrorCode.SELLER_DOCUMENT_SELF_REVIEW);
        }
        if (seller.getStatus() != SellerStatus.DRAFT && seller.getStatus() != SellerStatus.PENDING_VERIFICATION) {
            throw SellerDocumentAccess.conflict();
        }
        return seller;
    }

    private SellerDocument pendingReview(UUID sellerId, UUID id) {
        var document = access.active(sellerId, id);
        if (documents.findBySellerIdAndDocumentTypeAndState(
                sellerId, document.getDocumentType(), DocumentState.STAGED).isPresent()) {
            throw SellerDocumentAccess.conflict();
        }
        return document;
    }
}
