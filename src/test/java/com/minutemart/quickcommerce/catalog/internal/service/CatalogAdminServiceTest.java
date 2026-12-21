package com.minutemart.quickcommerce.catalog.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.catalog.api.StorageType;
import com.minutemart.quickcommerce.catalog.api.UnitOfMeasure;
import com.minutemart.quickcommerce.catalog.events.SkuCreatedEvent;
import com.minutemart.quickcommerce.catalog.events.SkuStatusChangedEvent;
import com.minutemart.quickcommerce.catalog.internal.dto.AddSkuImageRequest;
import com.minutemart.quickcommerce.catalog.internal.dto.SkuImageResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.SkuResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.UpsertCategoryRequest;
import com.minutemart.quickcommerce.catalog.internal.dto.UpsertProductRequest;
import com.minutemart.quickcommerce.catalog.internal.dto.UpsertSkuRequest;
import com.minutemart.quickcommerce.catalog.internal.entity.Category;
import com.minutemart.quickcommerce.catalog.internal.entity.ProductSku;
import com.minutemart.quickcommerce.catalog.internal.entity.SkuImage;
import com.minutemart.quickcommerce.catalog.internal.enums.CatalogErrorCode;
import com.minutemart.quickcommerce.catalog.internal.enums.CatalogStatus;
import com.minutemart.quickcommerce.catalog.internal.exception.CatalogException;
import com.minutemart.quickcommerce.catalog.internal.repository.BrandRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.CategoryRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.ProductRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.ProductSkuRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.SkuImageRepository;
import com.minutemart.quickcommerce.shared.media.MediaTestSettings;
import com.minutemart.quickcommerce.shared.media.MediaUrlResolver;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

class CatalogAdminServiceTest {

    private CategoryRepository categoryRepository;
    private BrandRepository brandRepository;
    private ProductRepository productRepository;
    private ProductSkuRepository productSkuRepository;
    private SkuImageRepository skuImageRepository;
    private ApplicationEventPublisher eventPublisher;
    private CatalogAdminService service;

    @BeforeEach
    void setUp() {
        categoryRepository = mock(CategoryRepository.class);
        brandRepository = mock(BrandRepository.class);
        productRepository = mock(ProductRepository.class);
        productSkuRepository = mock(ProductSkuRepository.class);
        skuImageRepository = mock(SkuImageRepository.class);
        eventPublisher = mock(ApplicationEventPublisher.class);
        service = new CatalogAdminService(
                categoryRepository,
                brandRepository,
                productRepository,
                productSkuRepository,
                skuImageRepository,
                eventPublisher,
                mock(CatalogMediaLifecycle.class),
                new MediaUrlResolver(MediaTestSettings.CDN));
    }

    @Test
    void echoingCurrentCdnUrlKeepsManagedCategoryAttachment() {
        UUID id = UUID.randomUUID();
        UUID attachment = UUID.randomUUID();
        Category category = new Category(null, "Dairy", "dairy", null, null, 0, CatalogStatus.ACTIVE, Instant.now());
        ReflectionTestUtils.setField(category, "id", id);
        category.attachImage(attachment, Instant.now());
        when(categoryRepository.findByIdForUpdate(id)).thenReturn(Optional.of(category));
        when(categoryRepository.saveAndFlush(category)).thenReturn(category);
        String path = category.getImageUrl();
        String url = "https://cdn.example.org" + path;
        var request = UpsertCategoryRequest.builder().name("Milk").slug("milk").imageUrl(url).build();

        assertThat(service.updateCategory(id, request).imageUrl()).isEqualTo(url);
        assertThat(category.getImageUrl()).isEqualTo(path);
        assertThat(category.getMediaAttachmentId()).isEqualTo(attachment);
    }

    @Test
    void createCategoryRejectsDuplicateSlug() {
        when(categoryRepository.existsBySlug("dairy-bakery")).thenReturn(true);

        UpsertCategoryRequest request = UpsertCategoryRequest.builder()
                .name("Dairy & Bakery")
                .slug("dairy-bakery")
                .build();

        assertThatThrownBy(() -> service.createCategory(request))
                .isInstanceOf(CatalogException.class)
                .satisfies(ex -> {
                    CatalogException ce = (CatalogException) ex;
                    assertThat(ce.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ce.getCode()).isEqualTo(CatalogErrorCode.CATEGORY_SLUG_EXISTS);
                });
    }

    @Test
    void updateCategoryDetectsCycleWhenParentIsDescendant() {
        UUID rootId = UUID.randomUUID();
        UUID childId = UUID.randomUUID();
        Category root = new Category(null, "Dairy", "dairy", null, null, 0, CatalogStatus.ACTIVE, Instant.now());
        Category child = new Category(rootId, "Milk", "milk", null, null, 0, CatalogStatus.ACTIVE, Instant.now());
        ReflectionTestUtils.setField(root, "id", rootId);
        ReflectionTestUtils.setField(child, "id", childId);

        when(categoryRepository.findByIdForUpdate(rootId)).thenReturn(Optional.of(root));
        when(categoryRepository.findById(childId)).thenReturn(Optional.of(child));
        when(categoryRepository.existsBySlugAndIdNot("dairy", rootId)).thenReturn(false);

        UpsertCategoryRequest request = UpsertCategoryRequest.builder()
                .parentId(childId)
                .name("Dairy")
                .slug("dairy")
                .build();

        assertThatThrownBy(() -> service.updateCategory(rootId, request))
                .isInstanceOf(CatalogException.class)
                .satisfies(ex -> {
                    CatalogException ce = (CatalogException) ex;
                    assertThat(ce.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(ce.getCode()).isEqualTo(CatalogErrorCode.CATEGORY_CYCLE_DETECTED);
                });
    }

    @Test
    void createProductRejectsUnknownCategory() {
        UUID missingCategoryId = UUID.randomUUID();
        when(productRepository.existsBySlug("amul-taaza")).thenReturn(false);
        when(categoryRepository.existsById(missingCategoryId)).thenReturn(false);

        UpsertProductRequest request = UpsertProductRequest.builder()
                .categoryId(missingCategoryId)
                .name("Amul Taaza Toned Milk")
                .slug("amul-taaza")
                .build();

        assertThatThrownBy(() -> service.createProduct(request))
                .isInstanceOf(CatalogException.class)
                .satisfies(ex -> {
                    CatalogException ce = (CatalogException) ex;
                    assertThat(ce.getStatus()).isEqualTo(HttpStatus.NOT_FOUND);
                    assertThat(ce.getCode()).isEqualTo(CatalogErrorCode.CATEGORY_NOT_FOUND);
                });
    }

    @Test
    void createSkuUppercasesSkuCode() {
        UUID productId = UUID.randomUUID();
        UUID skuId = UUID.randomUUID();
        when(productRepository.existsById(productId)).thenReturn(true);
        when(productSkuRepository.existsBySkuCode("AMUL-MLK-500")).thenReturn(false);
        when(productSkuRepository.saveAndFlush(any(ProductSku.class))).thenAnswer(inv -> {
            ProductSku saved = inv.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", skuId);
            return saved;
        });

        UpsertSkuRequest request = UpsertSkuRequest.builder()
                .skuCode("amul-mlk-500")
                .name("Amul Taaza 500ml")
                .packQuantity(new BigDecimal("500"))
                .unitOfMeasure(UnitOfMeasure.ML)
                .storageType(StorageType.CHILLED)
                .perishable(true)
                .build();

        SkuResponse response = service.createSku(productId, request);

        assertThat(response.id()).isEqualTo(skuId);
        assertThat(response.skuCode()).isEqualTo("AMUL-MLK-500");
        assertThat(response.perishable()).isTrue();
        verify(eventPublisher).publishEvent(any(SkuCreatedEvent.class));
    }

    @Test
    void updateSkuPublishesStatusChangedEventWhenStatusChanges() {
        UUID productId = UUID.randomUUID();
        UUID skuId = UUID.randomUUID();
        ProductSku existing = new ProductSku(
                productId, "AMUL-500", "Amul 500ml", new BigDecimal("500"), UnitOfMeasure.ML,
                null, null, 2, StorageType.CHILLED, true, SkuStatus.ACTIVE, Instant.now());
        ReflectionTestUtils.setField(existing, "id", skuId);

        when(productSkuRepository.findById(skuId)).thenReturn(Optional.of(existing));
        when(productSkuRepository.existsBySkuCodeAndIdNot("AMUL-500", skuId)).thenReturn(false);
        when(productSkuRepository.saveAndFlush(existing)).thenReturn(existing);
        when(skuImageRepository.findAllBySkuIdOrderByPrimaryImageDescDisplayOrderAsc(skuId))
                .thenReturn(java.util.List.of());

        UpsertSkuRequest request = UpsertSkuRequest.builder()
                .skuCode("AMUL-500")
                .name("Amul 500ml")
                .packQuantity(new BigDecimal("500"))
                .unitOfMeasure(UnitOfMeasure.ML)
                .status(SkuStatus.DISCONTINUED)
                .build();

        SkuResponse updated = service.updateSku(skuId, request);

        assertThat(updated.status()).isEqualTo(SkuStatus.DISCONTINUED);
        verify(eventPublisher).publishEvent(any(SkuStatusChangedEvent.class));
    }

    @Test
    void addSkuImageAutoMarksFirstAsPrimaryAndReplacesPrimaryOnSubsequentPrimary() {
        UUID productId = UUID.randomUUID();
        UUID skuId = UUID.randomUUID();
        ProductSku sku = new ProductSku(
                productId, "AMUL-500", "Amul 500ml", new BigDecimal("500"), UnitOfMeasure.ML,
                null, null, 2, StorageType.CHILLED, true, SkuStatus.ACTIVE, Instant.now());
        ReflectionTestUtils.setField(sku, "id", skuId);

        SkuImage existingPrimary = new SkuImage(
                skuId, "https://cdn.minutemart.in/1.jpg", "Front", 0, true, Instant.now());
        ReflectionTestUtils.setField(existingPrimary, "id", UUID.randomUUID());

        when(productSkuRepository.findByIdForUpdate(skuId)).thenReturn(Optional.of(sku));
        when(skuImageRepository.countBySkuId(skuId)).thenReturn(1L);
        when(skuImageRepository.findBySkuIdAndPrimaryImageTrue(skuId)).thenReturn(Optional.of(existingPrimary));
        when(skuImageRepository.saveAndFlush(any(SkuImage.class))).thenAnswer(inv -> {
            SkuImage img = inv.getArgument(0);
            if (img.getId() == null) {
                ReflectionTestUtils.setField(img, "id", UUID.randomUUID());
            }
            return img;
        });

        SkuImageResponse response = service.addSkuImage(
                skuId, new AddSkuImageRequest("https://cdn.minutemart.in/2.jpg", "New Front", 1, true));

        assertThat(existingPrimary.isPrimaryImage()).isFalse();
        assertThat(response.isPrimary()).isTrue();

        InOrder order = inOrder(skuImageRepository);
        order.verify(skuImageRepository).saveAndFlush(existingPrimary);
        order.verify(skuImageRepository).saveAndFlush(any(SkuImage.class));
    }

    @Test
    void deletePrimarySkuImagePromotesNextImage() {
        UUID productId = UUID.randomUUID();
        UUID skuId = UUID.randomUUID();
        UUID primaryId = UUID.randomUUID();
        UUID fallbackId = UUID.randomUUID();
        ProductSku sku = new ProductSku(
                productId, "AMUL-500", "Amul 500ml", new BigDecimal("500"), UnitOfMeasure.ML,
                null, null, 2, StorageType.CHILLED, true, SkuStatus.ACTIVE, Instant.now());
        ReflectionTestUtils.setField(sku, "id", skuId);

        SkuImage primary = new SkuImage(skuId, "https://cdn.minutemart.in/1.jpg", null, 0, true, Instant.now());
        SkuImage fallback = new SkuImage(skuId, "https://cdn.minutemart.in/2.jpg", null, 1, false, Instant.now());
        ReflectionTestUtils.setField(primary, "id", primaryId);
        ReflectionTestUtils.setField(fallback, "id", fallbackId);

        when(productSkuRepository.findByIdForUpdate(skuId)).thenReturn(Optional.of(sku));
        when(skuImageRepository.findByIdAndSkuId(primaryId, skuId)).thenReturn(Optional.of(primary));
        when(skuImageRepository.findFirstBySkuIdAndIdNotOrderByDisplayOrderAscCreatedAtAsc(skuId, primaryId))
                .thenReturn(Optional.of(fallback));
        when(skuImageRepository.saveAndFlush(fallback)).thenReturn(fallback);

        service.deleteSkuImage(skuId, primaryId);

        assertThat(fallback.isPrimaryImage()).isTrue();
        InOrder order = inOrder(skuImageRepository);
        order.verify(skuImageRepository).delete(primary);
        order.verify(skuImageRepository).flush();
        order.verify(skuImageRepository).saveAndFlush(fallback);
    }
}
