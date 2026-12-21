package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.internal.dto.SellerDocumentUpload;
import com.minutemart.quickcommerce.seller.internal.entity.Seller;
import com.minutemart.quickcommerce.seller.internal.entity.SellerDocument;
import com.minutemart.quickcommerce.seller.internal.enums.DocumentState;
import com.minutemart.quickcommerce.seller.internal.enums.SellerDocumentType;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.enums.SellerStatus;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.SellerDocumentRepository;
import com.minutemart.quickcommerce.storage.api.StoredObjectReference;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SellerDocumentTransactions {
    private final SellerDocumentAccess access;
    private final BankChequePolicy bankCheques;
    private final SellerDocumentRepository documents;

    @Transactional(readOnly = true)
    public UUID authorize(UUID owner, SellerDocumentType type, SellerDocumentUpload upload) {
        Seller seller = access.owner(owner);
        seller.requireDraft();
        validate(seller, type, upload);
        return seller.getId();
    }

    public UUID stage(UUID owner, UUID sellerId, SellerDocumentType type, SellerDocumentUpload upload,
            UUID storageId, String fingerprint) {
        Seller seller = access.lockDraft(owner);
        if (!sellerId.equals(seller.getId())) { throw SellerDocumentAccess.conflict(); }
        validate(seller, type, upload);
        var existing = documents.findBySellerIdAndDocumentTypeAndIdempotencyKey(
                seller.getId(), type, upload.idempotencyKey());
        if (existing.isPresent()) {
            existing.get().checkReplay(storageId, fingerprint);
            return existing.get().getId();
        }
        if (documents.findBySellerIdAndDocumentTypeAndState(seller.getId(), type, DocumentState.STAGED).isPresent()) {
            throw SellerDocumentAccess.conflict();
        }
        return documents.saveAndFlush(new SellerDocument(
                seller.getId(), type, upload, storageId, fingerprint, Instant.now())).getId();
    }

    public boolean publish(UUID sellerId, UUID id) {
        Seller seller = access.lock(sellerId);
        var staged = documents.findBySellerIdAndIdAndState(sellerId, id, DocumentState.STAGED);
        if (staged.isEmpty()) {
            return documents.findBySellerIdAndIdAndState(sellerId, id, DocumentState.ACTIVE).isPresent();
        }
        SellerDocument next = staged.get();
        Instant now = Instant.now();
        if (seller.getStatus() != SellerStatus.DRAFT || next.expired(now)
                || !SellerDocumentPolicy.matches(seller, next.getDocumentType(),
                        next.getDocumentNumber(), next.getExpiresAt())) {
            next.retire(now);
            return false;
        }
        documents.findBySellerIdAndDocumentTypeAndState(sellerId, next.getDocumentType(), DocumentState.ACTIVE)
                .ifPresent(previous -> {
                    bankCheques.onRetirement(previous, now);
                    previous.retire(now);
                });
        documents.flush();
        next.activate(now);
        return true;
    }

    @Transactional(readOnly = true)
    public StoredObjectReference visible(UUID sellerId, UUID id) {
        return reference(access.active(sellerId, id));
    }

    record Work(UUID id, DocumentState state, StoredObjectReference reference) {}

    @Transactional(readOnly = true)
    public List<Work> due() {
        return documents.findByRetryAtLessThanEqualOrderByRetryAtAsc(Instant.now(), PageRequest.of(0, 50))
                .stream().map(d -> new Work(d.getId(), d.getState(), reference(d))).toList();
    }

    public void complete(Work work, boolean finished) {
        UUID sellerId = work.reference().ownerId();
        access.lock(sellerId);
        // A concurrent publisher or delete may have moved this document to a different state.
        documents.findBySellerIdAndIdAndState(sellerId, work.id(), work.state()).ifPresent(document -> {
            Instant now = Instant.now();
            if (!finished) {
                document.retryLater(now.plus(Duration.ofMinutes(5)));
            } else if (work.state() == DocumentState.STAGED) {
                document.retire(now);
            } else if (work.state() == DocumentState.DELETE_PENDING) {
                document.deleted(now);
            }
        });
    }

    private static StoredObjectReference reference(SellerDocument document) {
        return new StoredObjectReference(document.getStorageObjectId(), "seller",
                document.getDocumentType().name(), document.getSellerId());
    }

    private static void validate(Seller seller, SellerDocumentType type, SellerDocumentUpload upload) {
        if (upload.expiresAt() != null && !upload.expiresAt().isAfter(Instant.now())) {
            throw new SellerException(HttpStatus.BAD_REQUEST, SellerErrorCode.SELLER_DOCUMENT_EXPIRED);
        }
        if (!SellerDocumentPolicy.matches(seller, type, upload.documentNumber(), upload.expiresAt())) {
            throw new SellerException(HttpStatus.BAD_REQUEST, SellerErrorCode.SELLER_DOCUMENT_METADATA_INVALID);
        }
    }
}
