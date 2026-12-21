package com.minutemart.quickcommerce.catalog.internal.service;

import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.catalog.internal.dto.BrandResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.CategoryResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.SkuImageResponse;
import com.minutemart.quickcommerce.catalog.internal.entity.MediaAttachment;
import com.minutemart.quickcommerce.catalog.internal.enums.CatalogStatus;
import com.minutemart.quickcommerce.catalog.internal.enums.MediaAttachmentState;
import com.minutemart.quickcommerce.catalog.internal.enums.MediaOwnerType;
import com.minutemart.quickcommerce.catalog.internal.enums.ProductStatus;
import com.minutemart.quickcommerce.catalog.internal.exception.CatalogException;
import com.minutemart.quickcommerce.catalog.internal.repository.BrandRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.CategoryRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.MediaAttachmentRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.ProductSkuRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.SkuImageRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.SkuMediaQueries;
import com.minutemart.quickcommerce.shared.media.MediaException;
import com.minutemart.quickcommerce.shared.media.MediaUrlResolver;
import com.minutemart.quickcommerce.storage.api.StoredObjectReference;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class CatalogMediaTransactions {
    private final MediaAttachmentRepository attachments;
    private final SkuMediaQueries skuMediaQueries;
    private final CategoryRepository categories;
    private final BrandRepository brands;
    private final ProductSkuRepository skus;
    private final SkuImageRepository images;
    private final CatalogAdminService admin;
    private final CatalogMediaLifecycle lifecycle;
    private final EntityManager entityManager;
    private final MediaUrlResolver urls;

    public void authorize(MediaOwnerType type, UUID ownerId) { lockOwner(type, ownerId); }

    public MediaAttachment stage(MediaOwnerType type, UUID ownerId, UUID storageId,
            String key, String fingerprint, String alt, int order, boolean primary) {
        lockOwner(type, ownerId);
        var existing = attachments.findByOwnerTypeAndOwnerIdAndIdempotencyKey(type, ownerId, key);
        if (existing.isPresent()) {
            entityManager.refresh(existing.get());
            existing.get().verifyReplay(fingerprint);
            if (!existing.get().getStorageObjectId().equals(storageId)) { throw MediaException.conflict(); }
            return existing.get();
        }
        if (type != MediaOwnerType.SKU
                && !attachments.findByOwnerTypeAndOwnerIdAndState(type, ownerId, MediaAttachmentState.STAGED).isEmpty()) {
            throw MediaException.conflict();
        }
        return attachments.saveAndFlush(new MediaAttachment(
                type, ownerId, storageId, key, fingerprint, alt, order, primary, Instant.now()));
    }

    public MediaAttachment publish(UUID attachmentId) {
        var attachment = lockedAttachment(attachmentId);
        if (attachment.getState() == MediaAttachmentState.PUBLISHED) { return attachment; }
        if (attachment.getState() != MediaAttachmentState.STAGED) { throw MediaException.conflict(); }
        Instant now = Instant.now();
        UUID imageId = null;
        switch (attachment.getOwnerType()) {
            case SKU -> imageId = admin.addManagedSkuImage(attachment.getOwnerId(), attachment.getId(),
                    attachment.getAltText(), attachment.getDisplayOrder(), attachment.isMakePrimary()).id();
            case CATEGORY -> {
                var category = categories.findById(attachment.getOwnerId()).orElseThrow(CatalogException::categoryNotFound);
                lifecycle.retire(category.getMediaAttachmentId());
                category.attachImage(attachment.getId(), now);
            }
            case BRAND -> {
                var brand = brands.findById(attachment.getOwnerId()).orElseThrow(CatalogException::brandNotFound);
                lifecycle.retire(brand.getMediaAttachmentId());
                brand.attachLogo(attachment.getId(), now);
            }
        }
        attachment.publish(imageId);
        return attachments.saveAndFlush(attachment);
    }

    public void clear(MediaOwnerType type, UUID ownerId) {
        lockOwner(type, ownerId);
        lifecycle.cancelStaged(type, ownerId);
        switch (type) {
            case CATEGORY -> {
                var owner = categories.findById(ownerId).orElseThrow(CatalogException::categoryNotFound);
                lifecycle.retire(owner.getMediaAttachmentId());
                owner.clearImage(Instant.now());
            }
            case BRAND -> {
                var owner = brands.findById(ownerId).orElseThrow(CatalogException::brandNotFound);
                lifecycle.retire(owner.getMediaAttachmentId());
                owner.clearLogo(Instant.now());
            }
            case SKU -> throw new IllegalArgumentException("Delete a SKU image by image ID.");
        }
    }

    public boolean retireStaged(UUID id) {
        var attachment = lockedAttachment(id);
        if (attachment.getState() != MediaAttachmentState.STAGED) { return false; }
        attachment.retire(Instant.now());
        return true;
    }

    @Transactional(readOnly = true)
    public CategoryResponse categoryResponse(UUID id) {
        return CategoryResponse.from(categories.findById(id).orElseThrow(CatalogException::categoryNotFound), urls);
    }

    @Transactional(readOnly = true)
    public BrandResponse brandResponse(UUID id) {
        return BrandResponse.from(brands.findById(id).orElseThrow(CatalogException::brandNotFound), urls);
    }

    @Transactional(readOnly = true)
    public SkuImageResponse imageResponse(UUID skuId, UUID imageId) {
        return SkuImageResponse.from(images.findByIdAndSkuId(imageId, skuId).orElseThrow(CatalogException::skuImageNotFound), urls);
    }

    public void reschedule(UUID id, Instant nextAttempt, boolean deleted) {
        var attachment = lockedAttachment(id);
        if (deleted && attachment.getState() == MediaAttachmentState.DELETE_PENDING) {
            attachment.deleted();
        }
        attachment.retryLater(nextAttempt);
    }

    @Transactional(readOnly = true)
    public List<MediaAttachment> due() {
        return attachments.findByStateInAndRetryAtLessThanEqualOrderByRetryAtAsc(
                List.of(MediaAttachmentState.STAGED, MediaAttachmentState.DELETE_PENDING),
                Instant.now(), PageRequest.of(0, 50));
    }

    @Transactional(readOnly = true)
    public StoredObjectReference visible(MediaOwnerType type, UUID ownerId, UUID mediaId) {
        // A scalar query bypasses managed-entity cache state, including OSIV,
        // and evaluates owner visibility plus the current attachment together.
        var objectId = switch (type) {
            case SKU -> skuMediaQueries.findVisibleSkuObject(ownerId, mediaId, type,
                    MediaAttachmentState.PUBLISHED, SkuStatus.ACTIVE, ProductStatus.ACTIVE);
            case CATEGORY -> attachments.findVisibleCategoryObject(ownerId, mediaId, type,
                    MediaAttachmentState.PUBLISHED, CatalogStatus.ACTIVE);
            case BRAND -> attachments.findVisibleBrandObject(ownerId, mediaId, type,
                    MediaAttachmentState.PUBLISHED, CatalogStatus.ACTIVE);
        };
        return new StoredObjectReference(objectId.orElseThrow(MediaException::notFound), "catalog", type.name(), ownerId);
    }

    public static StoredObjectReference reference(MediaAttachment attachment) {
        return new StoredObjectReference(attachment.getStorageObjectId(), "catalog",
                attachment.getOwnerType().name(), attachment.getOwnerId());
    }

    private MediaAttachment lockedAttachment(UUID id) {
        var attachment = attachments.findById(id).orElseThrow(MediaException::notFound);
        lockOwner(attachment.getOwnerType(), attachment.getOwnerId());
        entityManager.refresh(attachment);
        return attachment;
    }

    private void lockOwner(MediaOwnerType type, UUID ownerId) {
        Object owner = switch (type) {
            case SKU -> skus.findByIdForUpdate(ownerId).orElseThrow(CatalogException::skuNotFound);
            case CATEGORY -> categories.findByIdForUpdate(ownerId).orElseThrow(CatalogException::categoryNotFound);
            case BRAND -> brands.findByIdForUpdate(ownerId).orElseThrow(CatalogException::brandNotFound);
        };
        entityManager.refresh(owner);
    }
}
