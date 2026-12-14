package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.internal.dto.SellerDocumentResponse;
import com.minutemart.quickcommerce.seller.internal.dto.SellerDocumentUpload;
import com.minutemart.quickcommerce.seller.internal.enums.SellerDocumentType;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.storage.api.StorageApi;
import com.minutemart.quickcommerce.storage.api.StorageObjectStatus;
import com.minutemart.quickcommerce.storage.api.StoreObjectCommand;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.InputStreamSource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class SellerDocumentStorage {
    private final SellerDocumentTransactions transactions;
    private final SellerDocumentService documents;
    private final StorageApi storage;

    public SellerDocumentResponse upload(UUID owner, SellerDocumentType type,
            SellerDocumentUpload upload, InputStream input) throws IOException {
        UUID sellerId = transactions.authorize(owner, type, upload);
        KycFile file = KycFile.read(input);
        String fingerprint = file.fingerprint(upload);
        var command = StoreObjectCommand.builder()
                .ownerModule("seller").ownerType(type.name()).ownerId(sellerId)
                .contentType(file.contentType()).idempotencyKey(upload.idempotencyKey())
                .requestFingerprint(fingerprint).build();
        UUID id = storage.store(command, new ByteArrayInputStream(file.bytes()), reservation -> {
            if (reservation.status() != StorageObjectStatus.PENDING && reservation.status() != StorageObjectStatus.READY) {
                throw SellerDocumentAccess.conflict();
            }
            return transactions.stage(owner, sellerId, type, upload, reservation.id(), fingerprint);
        });
        if (!transactions.publish(sellerId, id)) { throw SellerDocumentAccess.conflict(); }
        return documents.get(sellerId, id);
    }

    public record Download(String contentType, long sizeBytes, InputStreamSource source) {}

    public Download download(UUID sellerId, UUID id) {
        var reference = transactions.visible(sellerId, id);
        var snapshot = storage.find(reference).filter(s -> s.status() == StorageObjectStatus.READY)
                .orElseThrow(SellerDocumentStorage::missing);
        return new Download(snapshot.contentType(), snapshot.sizeBytes(), () ->
                storage.open(transactions.visible(sellerId, id)).orElseThrow(SellerDocumentStorage::missing).content());
    }

    private static SellerException missing() {
        return new SellerException(HttpStatus.NOT_FOUND, SellerErrorCode.SELLER_DOCUMENT_NOT_FOUND);
    }
}
