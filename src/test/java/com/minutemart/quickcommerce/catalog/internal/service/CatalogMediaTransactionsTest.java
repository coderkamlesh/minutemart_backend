package com.minutemart.quickcommerce.catalog.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.catalog.internal.entity.Category;
import com.minutemart.quickcommerce.catalog.internal.entity.MediaAttachment;
import com.minutemart.quickcommerce.catalog.internal.entity.ProductSku;
import com.minutemart.quickcommerce.catalog.internal.entity.SkuImage;
import com.minutemart.quickcommerce.catalog.internal.enums.CatalogStatus;
import com.minutemart.quickcommerce.catalog.internal.enums.MediaAttachmentState;
import com.minutemart.quickcommerce.catalog.internal.enums.MediaOwnerType;
import com.minutemart.quickcommerce.catalog.internal.enums.ProductStatus;
import com.minutemart.quickcommerce.catalog.internal.repository.BrandRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.CategoryRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.MediaAttachmentRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.ProductRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.ProductSkuRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.SkuImageRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.SkuMediaQueries;
import com.minutemart.quickcommerce.shared.media.MediaException;
import com.minutemart.quickcommerce.shared.media.MediaTestSettings;
import com.minutemart.quickcommerce.shared.media.MediaUrlResolver;
import com.minutemart.quickcommerce.storage.api.StoredObjectReference;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

class CatalogMediaTransactionsTest {

    private static final String KEY = "upload-key";
    private static final String FINGERPRINT = "a".repeat(64);
    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    private final MediaAttachmentRepository attachments = mock(MediaAttachmentRepository.class);
    private final SkuMediaQueries skuMediaQueries = mock(SkuMediaQueries.class);
    private final CategoryRepository categories = mock(CategoryRepository.class);
    private final BrandRepository brands = mock(BrandRepository.class);
    private final ProductSkuRepository skus = mock(ProductSkuRepository.class);
    private final ProductRepository products = mock(ProductRepository.class);
    private final SkuImageRepository images = mock(SkuImageRepository.class);
    private final EntityManager entityManager = mock(EntityManager.class);
    private final CatalogMediaLifecycle lifecycle = new CatalogMediaLifecycle(attachments);
    private final MediaUrlResolver urls = new MediaUrlResolver(MediaTestSettings.DIRECT);
    private final CatalogAdminService admin = new CatalogAdminService(categories, brands, products, skus,
            images, mock(ApplicationEventPublisher.class), lifecycle, urls);
    private final CatalogMediaTransactions transactions = new CatalogMediaTransactions(
            attachments, skuMediaQueries, categories, brands, skus, images, admin, lifecycle, entityManager, urls);

    private final UUID ownerId = UUID.randomUUID();
    private final UUID objectId = UUID.randomUUID();
    private final UUID imageId = UUID.randomUUID();

    @Test
    void skuVisibilityRequiresPublishedMediaWithAnActiveSkuAndProduct() {
        when(skuMediaQueries.findVisibleSkuObject(ownerId, imageId, MediaOwnerType.SKU,
                MediaAttachmentState.PUBLISHED, SkuStatus.ACTIVE, ProductStatus.ACTIVE))
                .thenReturn(Optional.of(objectId));

        assertThat(transactions.visible(MediaOwnerType.SKU, ownerId, imageId))
                .isEqualTo(new StoredObjectReference(objectId, "catalog", "SKU", ownerId));
        verify(skuMediaQueries).findVisibleSkuObject(ownerId, imageId, MediaOwnerType.SKU,
                MediaAttachmentState.PUBLISHED, SkuStatus.ACTIVE, ProductStatus.ACTIVE);
        verifyNoInteractions(skus, images, products, entityManager);
    }

    @Test
    void categoryVisibilityUsesPublishedMediaAndActiveOwnerFilters() {
        when(attachments.findVisibleCategoryObject(ownerId, imageId, MediaOwnerType.CATEGORY,
                MediaAttachmentState.PUBLISHED, CatalogStatus.ACTIVE)).thenReturn(Optional.of(objectId));

        assertThat(transactions.visible(MediaOwnerType.CATEGORY, ownerId, imageId))
                .isEqualTo(new StoredObjectReference(objectId, "catalog", "CATEGORY", ownerId));
        verify(attachments).findVisibleCategoryObject(ownerId, imageId, MediaOwnerType.CATEGORY,
                MediaAttachmentState.PUBLISHED, CatalogStatus.ACTIVE);
        verifyNoInteractions(categories, entityManager);
    }

    @Test
    void brandVisibilityUsesPublishedMediaAndActiveOwnerFilters() {
        when(attachments.findVisibleBrandObject(ownerId, imageId, MediaOwnerType.BRAND,
                MediaAttachmentState.PUBLISHED, CatalogStatus.ACTIVE)).thenReturn(Optional.of(objectId));

        assertThat(transactions.visible(MediaOwnerType.BRAND, ownerId, imageId))
                .isEqualTo(new StoredObjectReference(objectId, "catalog", "BRAND", ownerId));
        verify(attachments).findVisibleBrandObject(ownerId, imageId, MediaOwnerType.BRAND,
                MediaAttachmentState.PUBLISHED, CatalogStatus.ACTIVE);
        verifyNoInteractions(brands, entityManager);
    }

    @Test
    void missingScalarResultsHaveTheSameNotFoundResponseWithNoEntityFallback() {
        when(skuMediaQueries.findVisibleSkuObject(ownerId, imageId, MediaOwnerType.SKU,
                MediaAttachmentState.PUBLISHED, SkuStatus.ACTIVE, ProductStatus.ACTIVE)).thenReturn(Optional.empty());
        when(attachments.findVisibleCategoryObject(ownerId, imageId, MediaOwnerType.CATEGORY,
                MediaAttachmentState.PUBLISHED, CatalogStatus.ACTIVE)).thenReturn(Optional.empty());
        when(attachments.findVisibleBrandObject(ownerId, imageId, MediaOwnerType.BRAND,
                MediaAttachmentState.PUBLISHED, CatalogStatus.ACTIVE)).thenReturn(Optional.empty());

        assertMediaNotFound(() -> transactions.visible(MediaOwnerType.SKU, ownerId, imageId));
        assertMediaNotFound(() -> transactions.visible(MediaOwnerType.CATEGORY, ownerId, imageId));
        assertMediaNotFound(() -> transactions.visible(MediaOwnerType.BRAND, ownerId, imageId));

        verify(skuMediaQueries).findVisibleSkuObject(ownerId, imageId, MediaOwnerType.SKU,
                MediaAttachmentState.PUBLISHED, SkuStatus.ACTIVE, ProductStatus.ACTIVE);
        verify(attachments).findVisibleCategoryObject(ownerId, imageId, MediaOwnerType.CATEGORY,
                MediaAttachmentState.PUBLISHED, CatalogStatus.ACTIVE);
        verify(attachments).findVisibleBrandObject(ownerId, imageId, MediaOwnerType.BRAND,
                MediaAttachmentState.PUBLISHED, CatalogStatus.ACTIVE);
        verifyNoInteractions(skus, products, images, categories, brands, entityManager);
    }

    @Test
    void stageReturnsPublishedReplayAndRejectsChangedFingerprintOrRetiredKey() {
        var published = attachment(MediaOwnerType.SKU, ownerId);
        published.publish(imageId);
        var sku = mock(ProductSku.class);
        when(skus.findByIdForUpdate(ownerId)).thenReturn(Optional.of(sku));
        when(attachments.findByOwnerTypeAndOwnerIdAndIdempotencyKey(MediaOwnerType.SKU, ownerId, KEY))
                .thenReturn(Optional.of(published));

        assertThat(transactions.stage(MediaOwnerType.SKU, ownerId, objectId, KEY, FINGERPRINT, "Front", 2, true))
                .isSameAs(published);
        assertConflict(() -> transactions.stage(MediaOwnerType.SKU, ownerId, objectId, KEY,
                "b".repeat(64), "Back", 2, true));
        published.retire(NOW);
        assertConflict(() -> transactions.stage(MediaOwnerType.SKU, ownerId, objectId, KEY,
                FINGERPRINT, "Front", 2, true));
        verify(attachments, never()).saveAndFlush(any(MediaAttachment.class));
    }

    @Test
    void categoryCannotStageAnotherUploadWhileTheCurrentSlotIsInFlight() {
        var category = category(CatalogStatus.ACTIVE);
        var staged = attachment(MediaOwnerType.CATEGORY, ownerId);
        when(categories.findByIdForUpdate(ownerId)).thenReturn(Optional.of(category));
        when(attachments.findByOwnerTypeAndOwnerIdAndIdempotencyKey(MediaOwnerType.CATEGORY, ownerId, "new-key"))
                .thenReturn(Optional.empty());
        when(attachments.findByOwnerTypeAndOwnerIdAndState(MediaOwnerType.CATEGORY, ownerId, MediaAttachmentState.STAGED))
                .thenReturn(List.of(staged));

        assertConflict(() -> transactions.stage(MediaOwnerType.CATEGORY, ownerId, UUID.randomUUID(), "new-key",
                FINGERPRINT, null, 0, false));

        assertThat(staged.getState()).isEqualTo(MediaAttachmentState.STAGED);
        verify(attachments, never()).saveAndFlush(any(MediaAttachment.class));
    }

    @Test
    void publishReplacesExistingSkuPrimaryBeforePersistingPublishedAttachment() {
        var staged = attachment(MediaOwnerType.SKU, ownerId);
        var sku = mock(ProductSku.class);
        var previousPrimary = new SkuImage(ownerId, "https://cdn.example/milk.png", null, 0, true, NOW);
        when(attachments.findById(staged.getId())).thenReturn(Optional.of(staged));
        when(skus.findByIdForUpdate(ownerId)).thenReturn(Optional.of(sku));
        when(images.countBySkuId(ownerId)).thenReturn(1L);
        when(images.findBySkuIdAndPrimaryImageTrue(ownerId)).thenReturn(Optional.of(previousPrimary));
        when(images.saveAndFlush(any(SkuImage.class))).thenAnswer(invocation -> {
            SkuImage image = invocation.getArgument(0);
            if (image != previousPrimary) {
                ReflectionTestUtils.setField(image, "id", imageId);
                assertThat(image.getMediaAttachmentId()).isEqualTo(staged.getId());
                assertThat(image.getAltText()).isEqualTo("Front");
                assertThat(image.getDisplayOrder()).isEqualTo(2);
                assertThat(image.isPrimaryImage()).isTrue();
            }
            return image;
        });
        when(attachments.saveAndFlush(staged)).thenAnswer(invocation -> {
            assertThat(staged.getState()).isEqualTo(MediaAttachmentState.PUBLISHED);
            assertThat(staged.getImageId()).isEqualTo(imageId);
            return staged;
        });

        assertThat(transactions.publish(staged.getId())).isSameAs(staged);
        assertThat(previousPrimary.isPrimaryImage()).isFalse();
        var order = inOrder(images, attachments);
        order.verify(images).saveAndFlush(previousPrimary);
        order.verify(images).saveAndFlush(any(SkuImage.class));
        order.verify(attachments).saveAndFlush(staged);
    }

    @Test
    void categoryReplacementRetiresFormerAttachmentAndClearAlsoCancelsAnInFlightUpload() {
        var category = category(CatalogStatus.ACTIVE);
        var former = attachment(MediaOwnerType.CATEGORY, ownerId);
        former.publish(null);
        category.attachImage(former.getId(), NOW);
        var replacement = attachment(MediaOwnerType.CATEGORY, ownerId);
        var inFlight = attachment(MediaOwnerType.CATEGORY, ownerId);
        when(categories.findById(ownerId)).thenReturn(Optional.of(category));
        when(categories.findByIdForUpdate(ownerId)).thenReturn(Optional.of(category));
        when(attachments.findById(former.getId())).thenReturn(Optional.of(former));
        when(attachments.findById(replacement.getId())).thenReturn(Optional.of(replacement));
        when(attachments.findById(inFlight.getId())).thenReturn(Optional.of(inFlight));
        when(attachments.saveAndFlush(replacement)).thenReturn(replacement);
        when(attachments.findByOwnerTypeAndOwnerIdAndState(MediaOwnerType.CATEGORY, ownerId, MediaAttachmentState.STAGED))
                .thenReturn(List.of(inFlight));

        assertThat(transactions.publish(replacement.getId())).isSameAs(replacement);
        assertThat(category.getMediaAttachmentId()).isEqualTo(replacement.getId());
        assertThat(replacement.getState()).isEqualTo(MediaAttachmentState.PUBLISHED);
        assertThat(former.getState()).isEqualTo(MediaAttachmentState.DELETE_PENDING);

        transactions.clear(MediaOwnerType.CATEGORY, ownerId);

        assertThat(category.getMediaAttachmentId()).isNull();
        assertThat(category.getImageUrl()).isNull();
        assertThat(replacement.getState()).isEqualTo(MediaAttachmentState.DELETE_PENDING);
        assertThat(inFlight.getState()).isEqualTo(MediaAttachmentState.DELETE_PENDING);
        assertConflict(() -> transactions.publish(inFlight.getId()));
    }

    @Test
    void retireStagedReloadsAfterOwnerLockAndDoesNotRetireAConcurrentlyPublishedAttachment() {
        var stale = attachment(MediaOwnerType.SKU, ownerId);
        var sku = mock(ProductSku.class);
        when(attachments.findById(stale.getId())).thenReturn(Optional.of(stale));
        when(skus.findByIdForUpdate(ownerId)).thenReturn(Optional.of(sku));
        doAnswer(invocation -> {
            stale.publish(imageId);
            return null;
        }).when(entityManager).refresh(stale);

        assertThat(transactions.retireStaged(stale.getId())).isFalse();

        assertThat(stale.getState()).isEqualTo(MediaAttachmentState.PUBLISHED);
        assertThat(stale.getImageId()).isEqualTo(imageId);
        var order = inOrder(attachments, skus, entityManager);
        order.verify(attachments).findById(stale.getId());
        order.verify(skus).findByIdForUpdate(ownerId);
        order.verify(entityManager).refresh(sku);
        order.verify(entityManager).refresh(stale);
    }

    @Test
    void deletionRetryKeepsTheIntentPendingUntilStorageConfirms() {
        var retired = attachment(MediaOwnerType.SKU, ownerId);
        var sku = mock(ProductSku.class);
        retired.retire(NOW);
        when(attachments.findById(retired.getId())).thenReturn(Optional.of(retired));
        when(skus.findByIdForUpdate(ownerId)).thenReturn(Optional.of(sku));
        var nextAttempt = NOW.plusSeconds(300);

        transactions.reschedule(retired.getId(), nextAttempt, false);

        assertThat(retired.getState()).isEqualTo(MediaAttachmentState.DELETE_PENDING);
        assertThat(retired.getRetryAt()).isEqualTo(nextAttempt);

        transactions.reschedule(retired.getId(), nextAttempt, true);

        assertThat(retired.getState()).isEqualTo(MediaAttachmentState.DELETED);
    }

    private MediaAttachment attachment(MediaOwnerType type, UUID owner) {
        return new MediaAttachment(type, owner, objectId, KEY, FINGERPRINT, "Front", 2, true, NOW);
    }

    private Category category(CatalogStatus status) {
        var category = new Category(null, "Dairy", "dairy", null, null, 0, status, NOW);
        ReflectionTestUtils.setField(category, "id", ownerId);
        return category;
    }

    private static void assertMediaNotFound(ThrowingCallable action) {
        assertThatThrownBy(action).isInstanceOfSatisfying(MediaException.class, ex -> {
            assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(ex.getCode().name()).isEqualTo("MEDIA_NOT_FOUND");
        });
    }

    private static void assertConflict(ThrowingCallable action) {
        assertThatThrownBy(action).isInstanceOfSatisfying(MediaException.class,
                ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }
}
