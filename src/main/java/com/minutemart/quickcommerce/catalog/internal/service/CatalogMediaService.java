package com.minutemart.quickcommerce.catalog.internal.service;

import com.minutemart.quickcommerce.catalog.internal.dto.UploadSkuImageRequest;
import com.minutemart.quickcommerce.catalog.internal.entity.MediaAttachment;
import com.minutemart.quickcommerce.catalog.internal.enums.MediaAttachmentState;
import com.minutemart.quickcommerce.catalog.internal.enums.MediaOwnerType;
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
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.NOT_SUPPORTED)
public class CatalogMediaService {
    private final CatalogMediaTransactions transactions;
    private final StorageApi storage;

    public MediaAttachment upload(MediaOwnerType type, UUID ownerId, String key,
            InputStream input, UploadSkuImageRequest metadata) throws IOException {
        transactions.authorize(type, ownerId);
        String normalizedKey = MediaUploadKey.normalize(key);
        String alt = metadata == null || metadata.altText() == null || metadata.altText().isBlank()
                ? null : metadata.altText().trim();
        int order = metadata == null || metadata.displayOrder() == null ? 0 : metadata.displayOrder();
        boolean primary = metadata != null && Boolean.TRUE.equals(metadata.isPrimary());
        if ((alt != null && alt.length() > 255) || order < 0) { throw MediaException.invalidImage(); }
        var image = ImageSanitizer.sanitize(input);
        String canonical = image.sourceSha256() + ":" + (alt == null ? -1 : alt.length()) + ":"
                + (alt == null ? "" : alt) + ":" + order + ":" + primary;
        String fingerprint = ImageSanitizer.sha256(canonical.getBytes(StandardCharsets.UTF_8));
        var command = new StoreObjectCommand(
                "catalog", type.name(), ownerId, image.contentType(), normalizedKey, fingerprint);
        var attachment = storage.store(command, new ByteArrayInputStream(image.bytes()), reserved -> {
            if (reserved.status() != StorageObjectStatus.PENDING && reserved.status() != StorageObjectStatus.READY) {
                throw MediaException.conflict();
            }
            return transactions.stage(type, ownerId, reserved.id(), normalizedKey, fingerprint, alt, order, primary);
        });
        if (attachment.getState() != MediaAttachmentState.PUBLISHED) {
            attachment = transactions.publish(attachment.getId());
        }
        return attachment;
    }

    public void clear(MediaOwnerType type, UUID ownerId) { transactions.clear(type, ownerId); }

    public ImageDownload download(MediaOwnerType type, UUID ownerId, UUID mediaId) {
        var reference = transactions.visible(type, ownerId, mediaId);
        var object = storage.find(reference).filter(s -> s.status() == StorageObjectStatus.READY)
                .orElseThrow(MediaException::notFound);
        return new ImageDownload(object.contentType(), object.sizeBytes(), object.sha256(), () -> {
            var current = transactions.visible(type, ownerId, mediaId);
            return storage.open(current).orElseThrow(MediaException::notFound).content();
        });
    }

}
