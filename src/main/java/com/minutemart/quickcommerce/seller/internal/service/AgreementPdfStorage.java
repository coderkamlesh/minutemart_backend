package com.minutemart.quickcommerce.seller.internal.service;

import com.minutemart.quickcommerce.seller.internal.dto.AgreementResponse;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.shared.media.ImageSanitizer;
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
public class AgreementPdfStorage {
    private final AgreementPdfTransactions transactions;
    private final StorageApi storage;

    public AgreementResponse upload(UUID sellerId, UUID id, UUID admin, long version, InputStream input)
            throws IOException {
        transactions.authorize(sellerId, id, admin, version);
        byte[] bytes = input.readNBytes(ImageSanitizer.MAX_BYTES + 1);
        if (bytes.length > ImageSanitizer.MAX_BYTES) {
            throw new SellerException(HttpStatus.CONTENT_TOO_LARGE, SellerErrorCode.SELLER_DOCUMENT_TOO_LARGE);
        }
        if (bytes.length < 5 || bytes[0] != '%' || bytes[1] != 'P' || bytes[2] != 'D'
                || bytes[3] != 'F' || bytes[4] != '-') {
            throw invalidPdf();
        }
        try {
            KycPdfValidator.validate(bytes);
        } catch (SellerException ex) {
            throw invalidPdf();
        }
        String hash = ImageSanitizer.sha256(bytes);
        var command = StoreObjectCommand.builder()
                .ownerModule("seller").ownerType(AgreementPdfTransactions.OWNER_TYPE).ownerId(id)
                .contentType("application/pdf").idempotencyKey(version + ":" + hash)
                .requestFingerprint(hash).build();
        UUID objectId = storage.store(command, new ByteArrayInputStream(bytes), snapshot -> {
            if (snapshot.status() != StorageObjectStatus.PENDING && snapshot.status() != StorageObjectStatus.READY) {
                throw AgreementAccess.conflict();
            }
            return transactions.stage(sellerId, id, admin, version, snapshot.id());
        });
        return transactions.publish(id, objectId);
    }

    public record Download(long sizeBytes, InputStreamSource source) {}

    public Download forOwner(UUID owner, UUID id) {
        return download(owner, id, false);
    }

    public Download forAdmin(UUID sellerId, UUID id) {
        return download(sellerId, id, true);
    }

    private Download download(UUID scope, UUID id, boolean admin) {
        var reference = transactions.visible(scope, id, admin);
        var file = storage.find(reference).filter(s -> s.status() == StorageObjectStatus.READY)
                .orElseThrow(AgreementAccess::missing);
        return new Download(file.sizeBytes(), () -> {
            if (!reference.equals(transactions.visible(scope, id, admin))) { throw AgreementAccess.conflict(); }
            return storage.open(reference).orElseThrow(AgreementAccess::missing).content();
        });
    }

    private static SellerException invalidPdf() {
        return new SellerException(HttpStatus.BAD_REQUEST, SellerErrorCode.AGREEMENT_PDF_REQUIRED);
    }
}
