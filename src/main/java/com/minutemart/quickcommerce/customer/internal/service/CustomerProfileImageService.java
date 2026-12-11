package com.minutemart.quickcommerce.customer.internal.service;

import com.minutemart.quickcommerce.customer.internal.enums.ProfileImageState;
import com.minutemart.quickcommerce.shared.media.ImageDownload;
import com.minutemart.quickcommerce.shared.media.ImageSanitizer;
import com.minutemart.quickcommerce.shared.media.MediaException;
import com.minutemart.quickcommerce.shared.media.MediaUploadKey;
import com.minutemart.quickcommerce.storage.api.StorageApi;
import com.minutemart.quickcommerce.storage.api.StorageObjectStatus;
import com.minutemart.quickcommerce.storage.api.StoreObjectCommand;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class CustomerProfileImageService {
    private final CustomerProfileImageTransactions transactions;
    private final StorageApi storage;

    public void upload(UUID accountId, String key, InputStream input) throws IOException {
        transactions.authorize(accountId);
        key = MediaUploadKey.normalize(key);
        var image = ImageSanitizer.sanitize(input);
        var reserved = storage.reserve(new StoreObjectCommand(
                "customer", "PROFILE_IMAGE", accountId, image.contentType(), key, image.sourceSha256()));
        if (reserved.status() != StorageObjectStatus.PENDING && reserved.status() != StorageObjectStatus.READY) {
            throw MediaException.conflict();
        }
        var attachment = transactions.stage(accountId, reserved.id(), key, image.sourceSha256());
        if (attachment.getState() != ProfileImageState.PUBLISHED) {
            storage.uploadReserved(CustomerProfileImageTransactions.reference(attachment), new ByteArrayInputStream(image.bytes()));
            transactions.publish(attachment.getId());
        }
    }

    public void clear(UUID accountId) { transactions.clear(accountId); }

    public ImageDownload download(UUID accountId, UUID mediaId) {
        var reference = transactions.visible(accountId, mediaId);
        var object = storage.find(reference).filter(s -> s.status() == StorageObjectStatus.READY)
                .orElseThrow(MediaException::notFound);
        return new ImageDownload(object.contentType(), object.sizeBytes(), object.sha256(), () -> {
            var current = transactions.visible(accountId, mediaId);
            return storage.openReady(current).orElseThrow(MediaException::notFound).content();
        });
    }

}
