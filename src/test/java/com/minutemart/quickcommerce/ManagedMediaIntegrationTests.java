package com.minutemart.quickcommerce;

import static com.minutemart.quickcommerce.catalog.internal.enums.MediaOwnerType.BRAND;
import static com.minutemart.quickcommerce.catalog.internal.enums.MediaOwnerType.CATEGORY;
import static com.minutemart.quickcommerce.catalog.internal.enums.MediaOwnerType.SKU;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.catalog.api.CatalogSkuApi;
import com.minutemart.quickcommerce.catalog.api.SkuCandidateQuery;
import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.catalog.api.StorageType;
import com.minutemart.quickcommerce.catalog.api.UnitOfMeasure;
import com.minutemart.quickcommerce.catalog.internal.dto.UploadSkuImageRequest;
import com.minutemart.quickcommerce.catalog.internal.entity.Brand;
import com.minutemart.quickcommerce.catalog.internal.entity.Category;
import com.minutemart.quickcommerce.catalog.internal.entity.MediaAttachment;
import com.minutemart.quickcommerce.catalog.internal.entity.Product;
import com.minutemart.quickcommerce.catalog.internal.entity.ProductSku;
import com.minutemart.quickcommerce.catalog.internal.entity.SkuImage;
import com.minutemart.quickcommerce.catalog.internal.enums.CatalogStatus;
import com.minutemart.quickcommerce.catalog.internal.enums.MediaAttachmentState;
import com.minutemart.quickcommerce.catalog.internal.enums.MediaOwnerType;
import com.minutemart.quickcommerce.catalog.internal.enums.ProductStatus;
import com.minutemart.quickcommerce.catalog.internal.enums.ProductType;
import com.minutemart.quickcommerce.catalog.internal.repository.BrandRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.CategoryRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.MediaAttachmentRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.ProductRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.ProductSkuRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.SkuImageRepository;
import com.minutemart.quickcommerce.catalog.internal.service.CatalogAdminService;
import com.minutemart.quickcommerce.catalog.internal.service.CatalogMediaReconciler;
import com.minutemart.quickcommerce.catalog.internal.service.CatalogMediaService;
import com.minutemart.quickcommerce.catalog.internal.service.CatalogMediaTransactions;
import com.minutemart.quickcommerce.customer.internal.entity.Customer;
import com.minutemart.quickcommerce.customer.internal.entity.ProfileImageAttachment;
import com.minutemart.quickcommerce.customer.internal.enums.ProfileImageState;
import com.minutemart.quickcommerce.customer.internal.repository.CustomerRepository;
import com.minutemart.quickcommerce.customer.internal.repository.ProfileImageAttachmentRepository;
import com.minutemart.quickcommerce.customer.internal.service.CustomerProfileImageReconciler;
import com.minutemart.quickcommerce.customer.internal.service.CustomerProfileImageService;
import com.minutemart.quickcommerce.customer.internal.service.CustomerProfileImageTransactions;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import com.minutemart.quickcommerce.shared.media.ImageDownload;
import com.minutemart.quickcommerce.shared.media.ImageSanitizer;
import com.minutemart.quickcommerce.shared.media.MediaException;
import com.minutemart.quickcommerce.storage.api.StorageApi;
import com.minutemart.quickcommerce.storage.api.StorageObjectStatus;
import com.minutemart.quickcommerce.storage.api.StoreObjectCommand;
import com.minutemart.quickcommerce.storage.api.StoredObjectReference;
import com.minutemart.quickcommerce.storage.internal.adapter.LocalObjectStorageAdapter;
import com.minutemart.quickcommerce.storage.internal.config.StorageProperties;
import com.minutemart.quickcommerce.storage.internal.repository.StorageObjectRepository;
import com.minutemart.quickcommerce.storage.internal.service.StorageObjectTransactionService;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

/** Uses the local test database with the dev profile's datasource credentials. */
@SpringBootTest(properties = {
        "storage.backend=local",
        "storage.local-root=./target/test-storage",
        "storage.cleanup-delay=PT24H",
        "spring.datasource.url=jdbc:postgresql://localhost:5432/minutemart_test"
})
@ActiveProfiles("dev")
class ManagedMediaIntegrationTests {

    private static final String FIXTURE_STORAGE_OWNERS = """
            (owner_module, owner_type, owner_id) IN (
                ('catalog', 'CATEGORY', ?), ('catalog', 'BRAND', ?),
                ('catalog', 'SKU', ?), ('catalog', 'SKU', ?),
                ('customer', 'PROFILE_IMAGE', ?), ('customer', 'PROFILE_IMAGE', ?)
            )
            """;

    @Autowired private TransactionTemplate transactionTemplate;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private CategoryRepository categories;
    @Autowired private BrandRepository brands;
    @Autowired private ProductRepository products;
    @Autowired private ProductSkuRepository skus;
    @Autowired private SkuImageRepository skuImages;
    @Autowired private MediaAttachmentRepository catalogAttachments;
    @Autowired private CustomerRepository customers;
    @Autowired private ProfileImageAttachmentRepository profileAttachments;
    @Autowired private StorageObjectRepository storedObjects;
    @Autowired private CatalogAdminService catalogAdmin;
    @Autowired private CatalogSkuApi catalogCandidates;
    @Autowired private CatalogMediaService catalogMedia;
    @Autowired private CatalogMediaTransactions catalogTransactions;
    @Autowired private CatalogMediaReconciler catalogReconciler;
    @Autowired private CustomerProfileImageService profileMedia;
    @Autowired private CustomerProfileImageTransactions profileTransactions;
    @Autowired private CustomerProfileImageReconciler profileReconciler;
    @Autowired private StorageApi storage;
    @Autowired private StorageProperties storageProperties;
    @Autowired private StorageObjectTransactionService storageTransactions;
    @Autowired private LocalObjectStorageAdapter localStorage;

    private Fixture fixture;

    @BeforeEach
    void createFixture() {
        fixture = transactionTemplate.execute(status -> {
            String suffix = UUID.randomUUID().toString();
            Instant now = Instant.now();
            var category = categories.saveAndFlush(new Category(
                    null, "Media fixture", "media-category-" + suffix, null, null, 0, CatalogStatus.ACTIVE, now));
            var brand = brands.saveAndFlush(new Brand(
                    "Media fixture", "media-brand-" + suffix, null, CatalogStatus.ACTIVE, now));
            var product = products.saveAndFlush(new Product(
                    category.getId(), brand.getId(), "Media fixture", "media-product-" + suffix,
                    null, ProductType.PHYSICAL, null, "IN", null, ProductStatus.ACTIVE, now));
            var sku = saveSku(product.getId(), "MEDIA-" + suffix, now);
            var otherSku = saveSku(product.getId(), "OTHER-MEDIA-" + suffix, now);
            var customer = saveCustomer(now);
            var otherCustomer = saveCustomer(now);
            return new Fixture(category.getId(), brand.getId(), product.getId(), sku.getId(), otherSku.getId(),
                    customer.getAccountId(), otherCustomer.getAccountId());
        });
    }

    @AfterEach
    void deleteOnlyFixtureRecordsAndObjects() {
        if (fixture == null) {
            return;
        }
        transactionTemplate.executeWithoutResult(status -> {
            var objects = jdbc.queryForList("""
                    WITH fixture_objects AS (
                        SELECT id, bucket, object_key FROM storage.storage_object WHERE
                    """ + FIXTURE_STORAGE_OWNERS + """
                    )
                    SELECT bucket, object_key FROM fixture_objects
                    UNION
                    SELECT attempt.bucket, attempt.object_key
                    FROM storage.retired_object_attempt attempt
                    JOIN fixture_objects obj ON obj.id = attempt.object_id
                    """, fixture.storageOwners());
            objects.forEach(row -> localStorage.delete((String) row.get("bucket"), (String) row.get("object_key")));

            // Product deletion cascades only to the fixture SKUs and their images.
            jdbc.update("DELETE FROM catalog.product WHERE id = ?", fixture.productId());
            jdbc.update("DELETE FROM catalog.category WHERE id = ?", fixture.categoryId());
            jdbc.update("DELETE FROM catalog.brand WHERE id = ?", fixture.brandId());
            jdbc.update("""
                    DELETE FROM catalog.media_attachment WHERE (owner_type, owner_id) IN
                        (('CATEGORY', ?), ('BRAND', ?), ('SKU', ?), ('SKU', ?))
                    """, fixture.categoryId(), fixture.brandId(), fixture.skuId(), fixture.otherSkuId());
            jdbc.update("DELETE FROM customer.customer WHERE account_id IN (?, ?)",
                    fixture.accountId(), fixture.otherAccountId());
            jdbc.update("DELETE FROM customer.profile_image_attachment WHERE account_id IN (?, ?)",
                    fixture.accountId(), fixture.otherAccountId());
            jdbc.update("DELETE FROM storage.storage_object WHERE " + FIXTURE_STORAGE_OWNERS, fixture.storageOwners());
        });
    }

    @Test
    void allFourMediaTypesPersistAndStreamBytesOnlyThroughTheOwnerScope() throws IOException {
        byte[] skuPng = png(0xAA1020);
        byte[] categoryPng = png(0x20AA10);
        byte[] brandPng = png(0x1020AA);
        byte[] profilePng = png(0x229933);
        var sku = uploadSku("sku-photo", skuPng, true);
        var category = uploadCatalog(CATEGORY, fixture.categoryId(), "category-photo", categoryPng);
        var brand = uploadCatalog(BRAND, fixture.brandId(), "brand-logo", brandPng);
        var profile = uploadProfile("profile-photo", profilePng);

        var skuResponse = catalogTransactions.imageResponse(fixture.skuId(), sku.getImageId());
        assertThat(skuResponse.imageUrl()).isEqualTo(
                "/api/v1/catalog/_managed-media/skus/" + fixture.skuId() + "/images/" + sku.getImageId());
        assertThat(skuResponse.isPrimary()).isTrue();

        // Both fixture codes contain the same unique suffix and share a product name.
        String keyword = skus.findById(fixture.skuId()).orElseThrow().getSkuCode();
        var firstPage = catalogCandidates.findPublishedCandidates(new SkuCandidateQuery(keyword, null, 1));
        assertThat(firstPage.hasMore()).isTrue();
        var firstCandidate = firstPage.items().getFirst();
        var secondPage = catalogCandidates.findPublishedCandidates(
                new SkuCandidateQuery(keyword, firstCandidate.cursor(), 1));
        assertThat(secondPage.hasMore()).isFalse();
        var secondCandidate = secondPage.items().getFirst();
        assertThat(List.of(firstCandidate.sku().id(), secondCandidate.sku().id()))
                .containsExactlyInAnyOrder(fixture.skuId(), fixture.otherSkuId());
        var withImage = firstCandidate.sku().id().equals(fixture.skuId()) ? firstCandidate : secondCandidate;
        assertThat(withImage.sku().primaryImageUrl()).isEqualTo(skuResponse.imageUrl());
        assertThat(catalogTransactions.categoryResponse(fixture.categoryId()).imageUrl()).isEqualTo(
                "/api/v1/catalog/_managed-media/categories/" + fixture.categoryId() + "/" + category.getId());
        assertThat(catalogTransactions.brandResponse(fixture.brandId()).logoUrl()).isEqualTo(
                "/api/v1/catalog/_managed-media/brands/" + fixture.brandId() + "/" + brand.getId());
        assertThat(profileTransactions.response(fixture.accountId()).profileImageUrl()).isEqualTo(
                "/api/v1/customer/profile/_managed-media/" + profile.getId());

        assertDownload(catalogMedia.download(SKU, fixture.skuId(), sku.getImageId()), skuPng);
        assertDownload(catalogMedia.download(CATEGORY, fixture.categoryId(), category.getId()), categoryPng);
        assertDownload(catalogMedia.download(BRAND, fixture.brandId(), brand.getId()), brandPng);
        assertDownload(profileMedia.download(fixture.accountId(), profile.getId()), profilePng);

        assertNotFound(() -> catalogMedia.download(SKU, fixture.otherSkuId(), sku.getImageId()));
        assertNotFound(() -> catalogMedia.download(CATEGORY, fixture.categoryId(), brand.getId()));
        assertNotFound(() -> profileMedia.download(fixture.otherAccountId(), profile.getId()));
        var profileRef = CustomerProfileImageTransactions.reference(profile);
        var wrongScope = new StoredObjectReference(
                profileRef.objectId(), profileRef.ownerModule(), profileRef.ownerType(), fixture.otherAccountId());
        assertThat(storage.open(wrongScope)).isEmpty();
    }

    @Test
    void replacementAndClearCommitUnlinksBeforeReconciliationDeletesOldBytes() throws IOException {
        byte[] oldPng = png(0xFF0000);
        byte[] newPng = png(0x0000FF);
        var sku = uploadSku("sku-photo", oldPng, false);
        var oldCategory = uploadCatalog(CATEGORY, fixture.categoryId(), "old-category", oldPng);
        var oldBrand = uploadCatalog(BRAND, fixture.brandId(), "old-brand", oldPng);
        var oldProfile = uploadProfile("old-profile", oldPng);
        var previouslyAuthorized = profileMedia.download(fixture.accountId(), oldProfile.getId());

        String oldCategoryUrl = catalogTransactions.categoryResponse(fixture.categoryId()).imageUrl();
        String oldBrandUrl = catalogTransactions.brandResponse(fixture.brandId()).logoUrl();
        var newCategory = uploadCatalog(CATEGORY, fixture.categoryId(), "new-category", newPng);
        var newBrand = uploadCatalog(BRAND, fixture.brandId(), "new-brand", newPng);
        var newProfile = uploadProfile("new-profile", newPng);

        assertThat(catalogTransactions.categoryResponse(fixture.categoryId()).imageUrl())
                .isNotEqualTo(oldCategoryUrl).endsWith("/" + newCategory.getId());
        assertThat(catalogTransactions.brandResponse(fixture.brandId()).logoUrl())
                .isNotEqualTo(oldBrandUrl).endsWith("/" + newBrand.getId());

        assertNotFound(() -> catalogMedia.download(CATEGORY, fixture.categoryId(), oldCategory.getId()));
        assertNotFound(() -> catalogMedia.download(BRAND, fixture.brandId(), oldBrand.getId()));
        assertNotFound(() -> profileMedia.download(fixture.accountId(), oldProfile.getId()));
        assertNotFound(() -> {
            try (var content = previouslyAuthorized.source().getInputStream()) {
                content.read();
            }
        });
        assertDownload(catalogMedia.download(CATEGORY, fixture.categoryId(), newCategory.getId()), newPng);
        assertDownload(catalogMedia.download(BRAND, fixture.brandId(), newBrand.getId()), newPng);
        assertDownload(profileMedia.download(fixture.accountId(), newProfile.getId()), newPng);

        catalogMedia.clear(CATEGORY, fixture.categoryId());
        catalogMedia.clear(BRAND, fixture.brandId());
        profileMedia.clear(fixture.accountId());
        catalogAdmin.deleteSkuImage(fixture.skuId(), sku.getImageId());

        assertThat(catalogTransactions.categoryResponse(fixture.categoryId()).imageUrl()).isNull();
        assertThat(catalogTransactions.brandResponse(fixture.brandId()).logoUrl()).isNull();
        assertThat(profileTransactions.response(fixture.accountId()).profileImageUrl()).isNull();
        assertNotFound(() -> catalogMedia.download(SKU, fixture.skuId(), sku.getImageId()));
        assertNotFound(() -> catalogMedia.download(CATEGORY, fixture.categoryId(), newCategory.getId()));
        assertNotFound(() -> catalogMedia.download(BRAND, fixture.brandId(), newBrand.getId()));
        assertNotFound(() -> profileMedia.download(fixture.accountId(), newProfile.getId()));

        var retiredCatalog = List.of(sku, oldCategory, newCategory, oldBrand, newBrand);
        var retiredProfiles = List.of(oldProfile, newProfile);
        retiredCatalog.forEach(attachment -> {
            assertCatalogState(attachment, MediaAttachmentState.DELETE_PENDING);
            assertStorage(CatalogMediaTransactions.reference(attachment), StorageObjectStatus.READY);
        });
        retiredProfiles.forEach(attachment -> {
            assertProfileState(attachment, ProfileImageState.DELETE_PENDING);
            assertStorage(CustomerProfileImageTransactions.reference(attachment), StorageObjectStatus.READY);
        });

        reconcile();

        retiredCatalog.forEach(attachment -> {
            assertCatalogState(attachment, MediaAttachmentState.DELETED);
            assertStorage(CatalogMediaTransactions.reference(attachment), StorageObjectStatus.DELETED);
        });
        retiredProfiles.forEach(attachment -> {
            assertProfileState(attachment, ProfileImageState.DELETED);
            assertStorage(CustomerProfileImageTransactions.reference(attachment), StorageObjectStatus.DELETED);
        });
    }

    @Test
    void reconciliationPublishesReadyBytesAfterAnInterruptedUpload() throws IOException {
        byte[] source = png(0xFF8800);
        byte[] sanitized = ImageSanitizer.sanitize(stream(source)).bytes();
        var category = stageCatalog(CATEGORY, fixture.categoryId(), "interrupted-category", source);
        var profile = stageProfile("interrupted-profile", source);
        var categoryRef = CatalogMediaTransactions.reference(category);
        var profileRef = CustomerProfileImageTransactions.reference(profile);

        // Commit the blob and its READY row, but deliberately skip the publication transaction.
        completeUpload(categoryRef, stream(sanitized));
        completeUpload(profileRef, stream(sanitized));
        makeStorageTtlPast(categoryRef, profileRef);

        assertStorage(categoryRef, StorageObjectStatus.READY);
        assertStorage(profileRef, StorageObjectStatus.READY);
        assertCatalogState(category, MediaAttachmentState.STAGED);
        assertProfileState(profile, ProfileImageState.STAGED);
        assertThat(catalogTransactions.categoryResponse(fixture.categoryId()).imageUrl()).isNull();
        assertThat(profileTransactions.response(fixture.accountId()).profileImageUrl()).isNull();
        assertNotFound(() -> catalogMedia.download(CATEGORY, fixture.categoryId(), category.getId()));
        assertNotFound(() -> profileMedia.download(fixture.accountId(), profile.getId()));

        reconcile();

        assertCatalogState(category, MediaAttachmentState.PUBLISHED);
        assertProfileState(profile, ProfileImageState.PUBLISHED);
        assertDownload(catalogMedia.download(CATEGORY, fixture.categoryId(), category.getId()), source);
        assertDownload(profileMedia.download(fixture.accountId(), profile.getId()), source);
    }

    @Test
    void reconciliationRetiresUnwrittenStagesWhenTheirStorageTtlElapses() throws IOException {
        byte[] source = png(0xFF1177);
        var category = stageCatalog(CATEGORY, fixture.categoryId(), "expired-category", source);
        var profile = stageProfile("expired-profile", source);
        var categoryRef = CatalogMediaTransactions.reference(category);
        var profileRef = CustomerProfileImageTransactions.reference(profile);
        makeStorageTtlPast(categoryRef, profileRef);
        assertCatalogState(category, MediaAttachmentState.STAGED);
        assertProfileState(profile, ProfileImageState.STAGED);
        assertStorage(categoryRef, StorageObjectStatus.PENDING);
        assertStorage(profileRef, StorageObjectStatus.PENDING);

        // Exercise the storage cleanup job's expiry step only for this fixture.
        storageTransactions.claimExpiredPending(categoryRef.objectId(), Instant.now());
        storageTransactions.claimExpiredPending(profileRef.objectId(), Instant.now());

        reconcile();

        assertCatalogState(category, MediaAttachmentState.DELETED);
        assertProfileState(profile, ProfileImageState.DELETED);
        assertStorage(categoryRef, StorageObjectStatus.DELETED);
        assertStorage(profileRef, StorageObjectStatus.DELETED);
    }

    @Test
    void cancelledStageCannotPublishEvenIfItsDelayedWriterMakesStorageReady() throws IOException {
        byte[] source = png(0xA000B0);
        byte[] sanitized = ImageSanitizer.sanitize(stream(source)).bytes();
        var brand = stageCatalog(BRAND, fixture.brandId(), "cancelled-brand", source);
        var profile = stageProfile("cancelled-profile", source);
        var brandRef = CatalogMediaTransactions.reference(brand);
        var profileRef = CustomerProfileImageTransactions.reference(profile);

        catalogMedia.clear(BRAND, fixture.brandId());
        profileMedia.clear(fixture.accountId());
        completeUpload(brandRef, stream(sanitized));
        completeUpload(profileRef, stream(sanitized));

        assertCatalogState(brand, MediaAttachmentState.DELETE_PENDING);
        assertProfileState(profile, ProfileImageState.DELETE_PENDING);
        assertConflict(() -> catalogTransactions.publish(brand.getId()));
        assertConflict(() -> profileTransactions.publish(profile.getId()));

        reconcile();

        assertNotFound(() -> catalogMedia.download(BRAND, fixture.brandId(), brand.getId()));
        assertNotFound(() -> profileMedia.download(fixture.accountId(), profile.getId()));
        assertCatalogState(brand, MediaAttachmentState.DELETED);
        assertProfileState(profile, ProfileImageState.DELETED);
        assertStorage(brandRef, StorageObjectStatus.DELETED);
        assertStorage(profileRef, StorageObjectStatus.DELETED);
    }

    @Test
    void replayKeepsPublishedAttachmentsAndRejectsChangedBytesForTheSameKey() throws IOException {
        byte[] initial = png(0x12AB34);
        byte[] changed = png(0x654321);
        var sku = uploadSku("retry-sku", initial, true);
        var profile = uploadProfile("retry-profile", initial);

        var skuReplay = uploadSku("retry-sku", initial, true);
        var profileReplay = uploadProfile("retry-profile", initial);

        assertThat(skuReplay.getId()).isEqualTo(sku.getId());
        assertThat(skuReplay.getImageId()).isEqualTo(sku.getImageId());
        assertThat(skuReplay.getStorageObjectId()).isEqualTo(sku.getStorageObjectId());
        assertThat(profileReplay.getId()).isEqualTo(profile.getId());
        assertThat(profileReplay.getStorageObjectId()).isEqualTo(profile.getStorageObjectId());
        assertConflict(() -> uploadSku("retry-sku", changed, true));
        assertConflict(() -> uploadProfile("retry-profile", changed));

        assertThat(skuImages.countBySkuId(fixture.skuId())).isEqualTo(1L);
        assertThat(profileAttachments.findByAccountIdAndState(fixture.accountId(), ProfileImageState.PUBLISHED))
                .hasSize(1);
        assertThat(jdbc.queryForList("SELECT id FROM storage.storage_object WHERE " + FIXTURE_STORAGE_OWNERS,
                fixture.storageOwners())).hasSize(2);
        assertDownload(catalogMedia.download(SKU, fixture.skuId(), sku.getImageId()), initial);
        assertDownload(profileMedia.download(fixture.accountId(), profile.getId()), initial);
    }

    @Test
    void concurrentDistinctPrimaryUploadsPersistTwoImagesButExactlyOnePrimary() throws Exception {
        byte[] firstPng = png(0x990011);
        byte[] secondPng = png(0x110099);
        var workers = Executors.newFixedThreadPool(2);
        var ready = new CountDownLatch(2);
        var start = new CountDownLatch(1);
        try {
            var first = workers.submit(() -> uploadAfterStart(ready, start, "primary-one", firstPng));
            var second = workers.submit(() -> uploadAfterStart(ready, start, "primary-two", secondPng));
            assertThat(ready.await(10, TimeUnit.SECONDS)).isTrue();
            start.countDown();
            var firstAttachment = first.get(15, TimeUnit.SECONDS);
            var secondAttachment = second.get(15, TimeUnit.SECONDS);

            var persisted = skuImages.findAllBySkuIdOrderByPrimaryImageDescDisplayOrderAsc(fixture.skuId());
            assertThat(persisted.stream().map(SkuImage::getId).toList())
                    .containsExactlyInAnyOrder(firstAttachment.getImageId(), secondAttachment.getImageId());
            assertThat(persisted.stream().filter(SkuImage::isPrimaryImage).count()).isEqualTo(1L);
            assertDownload(catalogMedia.download(SKU, fixture.skuId(), firstAttachment.getImageId()), firstPng);
            assertDownload(catalogMedia.download(SKU, fixture.skuId(), secondAttachment.getImageId()), secondPng);
        } finally {
            workers.shutdownNow();
            assertThat(workers.awaitTermination(15, TimeUnit.SECONDS)).isTrue();
        }
    }

    private MediaAttachment uploadAfterStart(CountDownLatch ready, CountDownLatch start, String key, byte[] source)
            throws IOException, InterruptedException {
        ready.countDown();
        if (!start.await(10, TimeUnit.SECONDS)) {
            throw new IllegalStateException("Timed out waiting for the concurrent upload start");
        }
        return uploadSku(key, source, true);
    }

    private MediaAttachment uploadSku(String key, byte[] source, boolean primary) throws IOException {
        return catalogMedia.upload(SKU, fixture.skuId(), key, stream(source),
                new UploadSkuImageRequest(key, "Test image", 0, primary));
    }

    private MediaAttachment uploadCatalog(MediaOwnerType type, UUID ownerId, String key, byte[] source)
            throws IOException {
        return catalogMedia.upload(type, ownerId, key, stream(source), null);
    }

    private ProfileImageAttachment uploadProfile(String key, byte[] source) throws IOException {
        profileMedia.upload(fixture.accountId(), key, stream(source));
        return profileAttachments.findByAccountIdAndIdempotencyKey(fixture.accountId(), key).orElseThrow();
    }

    private MediaAttachment stageCatalog(MediaOwnerType type, UUID ownerId, String key, byte[] source) {
        var canonical = ImageSanitizer.sha256(source) + ":-1::0:false";
        var fingerprint = ImageSanitizer.sha256(canonical.getBytes(StandardCharsets.UTF_8));
        var reservation = reserve(new StoreObjectCommand(
                "catalog", type.name(), ownerId, "image/png", key, fingerprint));
        return catalogTransactions.stage(type, ownerId, reservation.snapshot().id(), key, fingerprint, null, 0, false);
    }

    private ProfileImageAttachment stageProfile(String key, byte[] source) {
        var fingerprint = ImageSanitizer.sha256(source);
        var reservation = reserve(new StoreObjectCommand(
                "customer", "PROFILE_IMAGE", fixture.accountId(), "image/png", key, fingerprint));
        return profileTransactions.stage(fixture.accountId(), reservation.snapshot().id(), key, fingerprint);
    }

    private StorageObjectTransactionService.Reservation reserve(StoreObjectCommand command) {
        Instant now = Instant.now();
        return storageTransactions.reserve(command, "minutemart", now, now.plus(storageProperties.pendingTtl()));
    }

    private void completeUpload(StoredObjectReference reference, ByteArrayInputStream bytes) {
        var object = storedObjects.findById(reference.objectId()).orElseThrow();
        var command = new StoreObjectCommand(reference.ownerModule(), reference.ownerType(), reference.ownerId(),
                object.getContentType(), object.getIdempotencyKey(), object.getRequestFingerprint());
        UUID stagedId = storage.store(command, bytes, reservation -> reservation.id());
        assertThat(stagedId).isEqualTo(reference.objectId());
    }

    private void reconcile() {
        catalogReconciler.reconcile();
        profileReconciler.reconcile();
    }

    private void makeStorageTtlPast(StoredObjectReference catalog, StoredObjectReference profile) {
        assertThat(jdbc.update("""
                UPDATE storage.storage_object SET expires_at = CURRENT_TIMESTAMP - INTERVAL '1 second'
                WHERE id IN (?, ?)
                """, catalog.objectId(), profile.objectId())).isEqualTo(2);
    }

    private void assertCatalogState(MediaAttachment attachment, MediaAttachmentState state) {
        assertThat(catalogAttachments.findById(attachment.getId()).orElseThrow().getState()).isEqualTo(state);
    }

    private void assertProfileState(ProfileImageAttachment attachment, ProfileImageState state) {
        assertThat(profileAttachments.findById(attachment.getId()).orElseThrow().getState()).isEqualTo(state);
    }

    private void assertStorage(StoredObjectReference reference, StorageObjectStatus status) {
        assertThat(storage.find(reference).orElseThrow().status()).isEqualTo(status);
        var stored = storedObjects.findById(reference.objectId()).orElseThrow();
        assertThat(Files.isRegularFile(storageProperties.localRoot().resolve(stored.getBucket())
                .resolve(stored.getObjectKey())))
                .isEqualTo(status == StorageObjectStatus.READY);
    }

    private static void assertDownload(ImageDownload download, byte[] source) throws IOException {
        byte[] expected = ImageSanitizer.sanitize(stream(source)).bytes();
        assertThat(download.contentType()).isEqualTo("image/png");
        assertThat(download.sizeBytes()).isEqualTo(expected.length);
        assertThat(download.sha256()).isEqualTo(ImageSanitizer.sha256(expected));
        try (var content = download.source().getInputStream()) {
            assertThat(Arrays.equals(content.readAllBytes(), expected)).isTrue();
        }
    }

    private static void assertNotFound(ThrowingCallable read) {
        assertThatThrownBy(read)
                .isInstanceOf(MediaException.class)
                .satisfies(ex -> assertThat(((MediaException) ex).getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    private static void assertConflict(ThrowingCallable operation) {
        assertThatThrownBy(operation)
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    private ProductSku saveSku(UUID productId, String code, Instant now) {
        return skus.saveAndFlush(new ProductSku(productId, code, "Media test SKU", BigDecimal.ONE,
                UnitOfMeasure.PIECE, null, null, null, StorageType.AMBIENT, false, SkuStatus.ACTIVE, now));
    }

    private Customer saveCustomer(Instant now) {
        return customers.saveAndFlush(new Customer(
                UUID.randomUUID(), "Media", "Fixture", LocalDate.of(1990, 1, 1), now));
    }

    private static ByteArrayInputStream stream(byte[] bytes) {
        return new ByteArrayInputStream(bytes);
    }

    private static byte[] png(int rgb) throws IOException {
        var image = new BufferedImage(3, 2, BufferedImage.TYPE_INT_RGB);
        image.setRGB(1, 1, rgb);
        var output = new ByteArrayOutputStream();
        assertThat(ImageIO.write(image, "png", output)).isTrue();
        return output.toByteArray();
    }

    private record Fixture(
            UUID categoryId, UUID brandId, UUID productId, UUID skuId, UUID otherSkuId,
            UUID accountId, UUID otherAccountId) {
        Object[] storageOwners() {
            return new Object[] {categoryId, brandId, skuId, otherSkuId, accountId, otherAccountId};
        }
    }
}
