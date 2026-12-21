package com.minutemart.quickcommerce.catalog.internal.service;

import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.catalog.events.SkuCreatedEvent;
import com.minutemart.quickcommerce.catalog.events.SkuStatusChangedEvent;
import com.minutemart.quickcommerce.catalog.internal.dto.AddSkuImageRequest;
import com.minutemart.quickcommerce.catalog.internal.dto.BrandResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.CategoryResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.ProductResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.SkuImageResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.SkuResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.UpsertBrandRequest;
import com.minutemart.quickcommerce.catalog.internal.dto.UpsertCategoryRequest;
import com.minutemart.quickcommerce.catalog.internal.dto.UpsertProductRequest;
import com.minutemart.quickcommerce.catalog.internal.dto.UpsertSkuRequest;
import com.minutemart.quickcommerce.catalog.internal.entity.Brand;
import com.minutemart.quickcommerce.catalog.internal.entity.Category;
import com.minutemart.quickcommerce.catalog.internal.entity.Product;
import com.minutemart.quickcommerce.catalog.internal.entity.ProductSku;
import com.minutemart.quickcommerce.catalog.internal.entity.SkuImage;
import com.minutemart.quickcommerce.catalog.internal.enums.MediaOwnerType;
import com.minutemart.quickcommerce.catalog.internal.exception.CatalogException;
import com.minutemart.quickcommerce.catalog.internal.repository.BrandRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.CategoryRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.ProductRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.ProductSkuRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.SkuImageRepository;
import com.minutemart.quickcommerce.shared.media.ExternalMediaUrl;
import com.minutemart.quickcommerce.shared.media.MediaUrlResolver;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class CatalogAdminService {

    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final ProductRepository productRepository;
    private final ProductSkuRepository productSkuRepository;
    private final SkuImageRepository skuImageRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final CatalogMediaLifecycle mediaLifecycle;
    private final MediaUrlResolver urls;

    public CategoryResponse createCategory(UpsertCategoryRequest request) {
        String slug = request.slug().trim().toLowerCase(Locale.ROOT);
        if (categoryRepository.existsBySlug(slug)) {
            throw CatalogException.categorySlugExists();
        }
        if (request.parentId() != null && !categoryRepository.existsById(request.parentId())) {
            throw CatalogException.parentCategoryNotFound();
        }

        Category category = new Category(
                request.parentId(),
                request.name(),
                slug,
                request.description(),
                request.imageUrl(),
                request.displayOrder() == null ? 0 : request.displayOrder(),
                request.status(),
                Instant.now());

        return CategoryResponse.from(categoryRepository.saveAndFlush(category), urls);
    }

    public CategoryResponse updateCategory(UUID categoryId, UpsertCategoryRequest request) {
        Category category = categoryRepository.findByIdForUpdate(categoryId)
                .orElseThrow(CatalogException::categoryNotFound);

        String slug = request.slug().trim().toLowerCase(Locale.ROOT);
        if (categoryRepository.existsBySlugAndIdNot(slug, categoryId)) {
            throw CatalogException.categorySlugExists();
        }
        validateParentCategory(categoryId, request.parentId());
        String imageUrl = urls.normalizeUpdate(request.imageUrl(), category.getImageUrl());
        if (!ExternalMediaUrl.isCurrent(imageUrl, category.getImageUrl(), category.getMediaAttachmentId() != null)) {
            ExternalMediaUrl.validateReplacement(imageUrl, category.getImageUrl());
            mediaLifecycle.retire(category.getMediaAttachmentId());
            mediaLifecycle.cancelStaged(MediaOwnerType.CATEGORY, categoryId);
        }

        category.update(
                request.parentId(),
                request.name(),
                slug,
                request.description(),
                imageUrl,
                request.displayOrder() == null ? category.getDisplayOrder() : request.displayOrder(),
                request.status(),
                Instant.now());

        return CategoryResponse.from(categoryRepository.saveAndFlush(category), urls);
    }

    public BrandResponse createBrand(UpsertBrandRequest request) {
        String slug = request.slug().trim().toLowerCase(Locale.ROOT);
        if (brandRepository.existsBySlug(slug)) {
            throw CatalogException.brandSlugExists();
        }

        Brand brand = new Brand(
                request.name(),
                slug,
                request.logoUrl(),
                request.status(),
                Instant.now());

        return BrandResponse.from(brandRepository.saveAndFlush(brand), urls);
    }

    public BrandResponse updateBrand(UUID brandId, UpsertBrandRequest request) {
        Brand brand = brandRepository.findByIdForUpdate(brandId)
                .orElseThrow(CatalogException::brandNotFound);

        String slug = request.slug().trim().toLowerCase(Locale.ROOT);
        if (brandRepository.existsBySlugAndIdNot(slug, brandId)) {
            throw CatalogException.brandSlugExists();
        }

        String logoUrl = urls.normalizeUpdate(request.logoUrl(), brand.getLogoUrl());
        if (!ExternalMediaUrl.isCurrent(logoUrl, brand.getLogoUrl(), brand.getMediaAttachmentId() != null)) {
            ExternalMediaUrl.validateReplacement(logoUrl, brand.getLogoUrl());
            mediaLifecycle.retire(brand.getMediaAttachmentId());
            mediaLifecycle.cancelStaged(MediaOwnerType.BRAND, brandId);
        }
        brand.update(
                request.name(),
                slug,
                logoUrl,
                request.status(),
                Instant.now());

        return BrandResponse.from(brandRepository.saveAndFlush(brand), urls);
    }

    public ProductResponse createProduct(UpsertProductRequest request) {
        String slug = request.slug().trim().toLowerCase(Locale.ROOT);
        if (productRepository.existsBySlug(slug)) {
            throw CatalogException.productSlugExists();
        }
        ensureCategoryAndBrandExist(request.categoryId(), request.brandId());

        Product product = new Product(
                request.categoryId(),
                request.brandId(),
                request.name(),
                slug,
                request.description(),
                request.productType(),
                request.manufacturer(),
                request.countryOfOrigin(),
                request.taxCategoryId(),
                request.status(),
                Instant.now());

        Product saved = productRepository.saveAndFlush(product);
        return ProductResponse.from(saved, List.of());
    }

    public ProductResponse updateProduct(UUID productId, UpsertProductRequest request) {
        Product product = productRepository.findById(productId)
                .orElseThrow(CatalogException::productNotFound);

        String slug = request.slug().trim().toLowerCase(Locale.ROOT);
        if (productRepository.existsBySlugAndIdNot(slug, productId)) {
            throw CatalogException.productSlugExists();
        }
        ensureCategoryAndBrandExist(request.categoryId(), request.brandId());

        product.update(
                request.categoryId(),
                request.brandId(),
                request.name(),
                slug,
                request.description(),
                request.productType(),
                request.manufacturer(),
                request.countryOfOrigin(),
                request.taxCategoryId(),
                request.status(),
                Instant.now());

        Product saved = productRepository.saveAndFlush(product);
        List<SkuResponse> skus = productSkuRepository.findAllByProductIdOrderByCreatedAtAsc(saved.getId())
                .stream()
                .map(sku -> SkuResponse.from(
                        sku,
                        skuImageRepository.findAllBySkuIdOrderByPrimaryImageDescDisplayOrderAsc(sku.getId())
                                .stream()
                                .map(item -> SkuImageResponse.from(item, urls))
                                .toList()))
                .toList();
        return ProductResponse.from(saved, skus);
    }

    public SkuResponse createSku(UUID productId, UpsertSkuRequest request) {
        if (!productRepository.existsById(productId)) {
            throw CatalogException.productNotFound();
        }
        String skuCode = request.skuCode().trim().toUpperCase(Locale.ROOT);
        if (productSkuRepository.existsBySkuCode(skuCode)) {
            throw CatalogException.skuCodeExists();
        }

        Instant now = Instant.now();
        ProductSku sku = new ProductSku(
                productId,
                skuCode,
                request.name(),
                request.packQuantity(),
                request.unitOfMeasure(),
                request.netWeight(),
                request.grossWeight(),
                request.shelfLifeDays(),
                request.storageType(),
                Boolean.TRUE.equals(request.perishable()),
                request.status(),
                now);

        sku.updatePackDimensions(request.packLengthCm(), request.packWidthCm(), request.packHeightCm());
        ProductSku saved = productSkuRepository.saveAndFlush(sku);
        eventPublisher.publishEvent(SkuCreatedEvent.builder()
                .skuId(saved.getId())
                .productId(saved.getProductId())
                .skuCode(saved.getSkuCode())
                .name(saved.getName())
                .storageType(saved.getStorageType().name())
                .perishable(saved.isPerishable())
                .occurredAt(now)
                .build());
        return SkuResponse.from(saved, List.of());
    }

    public SkuResponse updateSku(UUID skuId, UpsertSkuRequest request) {
        ProductSku sku = productSkuRepository.findById(skuId)
                .orElseThrow(CatalogException::skuNotFound);

        String skuCode = request.skuCode().trim().toUpperCase(Locale.ROOT);
        if (productSkuRepository.existsBySkuCodeAndIdNot(skuCode, skuId)) {
            throw CatalogException.skuCodeExists();
        }

        SkuStatus previousStatus = sku.getStatus();
        Instant now = Instant.now();
        sku.update(
                skuCode,
                request.name(),
                request.packQuantity(),
                request.unitOfMeasure(),
                request.netWeight(),
                request.grossWeight(),
                request.shelfLifeDays(),
                request.storageType(),
                request.perishable() == null ? sku.isPerishable() : request.perishable(),
                request.status(),
                now);

        sku.updatePackDimensions(request.packLengthCm(), request.packWidthCm(), request.packHeightCm());
        ProductSku saved = productSkuRepository.saveAndFlush(sku);
        if (previousStatus != saved.getStatus()) {
            eventPublisher.publishEvent(SkuStatusChangedEvent.builder()
                    .skuId(saved.getId())
                    .productId(saved.getProductId())
                    .skuCode(saved.getSkuCode())
                    .previousStatus(previousStatus.name())
                    .newStatus(saved.getStatus().name())
                    .occurredAt(now)
                    .build());
        }
        List<SkuImageResponse> images = skuImageRepository
                .findAllBySkuIdOrderByPrimaryImageDescDisplayOrderAsc(saved.getId())
                .stream()
                .map(item -> SkuImageResponse.from(item, urls))
                .toList();
        return SkuResponse.from(saved, images);
    }

    public SkuImageResponse addSkuImage(UUID skuId, AddSkuImageRequest request) {
        return addSkuImage(skuId, request, null);
    }

    SkuImageResponse addManagedSkuImage(UUID skuId, UUID attachmentId, String altText, int order, boolean primary) {
        return addSkuImage(skuId, new AddSkuImageRequest(null, altText, order, primary), attachmentId);
    }

    private SkuImageResponse addSkuImage(UUID skuId, AddSkuImageRequest request, UUID attachmentId) {
        productSkuRepository.findByIdForUpdate(skuId)
                .orElseThrow(CatalogException::skuNotFound);

        long existingCount = skuImageRepository.countBySkuId(skuId);
        Instant now = Instant.now();
        boolean makePrimary = existingCount == 0 || Boolean.TRUE.equals(request.isPrimary());
        if (makePrimary && existingCount > 0) {
            skuImageRepository.findBySkuIdAndPrimaryImageTrue(skuId).ifPresent(existing -> {
                existing.unmarkPrimary(now);
                skuImageRepository.saveAndFlush(existing);
            });
        }

        SkuImage image = attachmentId == null ? new SkuImage(
                skuId,
                request.imageUrl(),
                request.altText(),
                request.displayOrder() == null ? 0 : request.displayOrder(),
                makePrimary,
                now) : SkuImage.managed(skuId, attachmentId, request.altText(),
                        request.displayOrder() == null ? 0 : request.displayOrder(), makePrimary, now);

        return SkuImageResponse.from(skuImageRepository.saveAndFlush(image), urls);
    }

    public void deleteSkuImage(UUID skuId, UUID imageId) {
        productSkuRepository.findByIdForUpdate(skuId)
                .orElseThrow(CatalogException::skuNotFound);

        SkuImage target = skuImageRepository.findByIdAndSkuId(imageId, skuId)
                .orElseThrow(CatalogException::skuImageNotFound);

        boolean wasPrimary = target.isPrimaryImage();
        mediaLifecycle.retire(target.getMediaAttachmentId());
        skuImageRepository.delete(target);
        skuImageRepository.flush();

        if (wasPrimary) {
            skuImageRepository.findFirstBySkuIdAndIdNotOrderByDisplayOrderAscCreatedAtAsc(skuId, target.getId())
                    .ifPresent(next -> {
                        next.markPrimary(Instant.now());
                        skuImageRepository.saveAndFlush(next);
                    });
        }
    }

    private void ensureCategoryAndBrandExist(UUID categoryId, UUID brandId) {
        if (!categoryRepository.existsById(categoryId)) {
            throw CatalogException.categoryNotFound();
        }
        if (brandId != null && !brandRepository.existsById(brandId)) {
            throw CatalogException.brandNotFound();
        }
    }

    private void validateParentCategory(UUID categoryId, UUID parentId) {
        if (parentId == null) {
            return;
        }
        if (categoryId.equals(parentId)) {
            throw CatalogException.categoryCycleDetected();
        }
        Set<UUID> visited = new HashSet<>();
        visited.add(categoryId);
        UUID current = parentId;
        while (current != null) {
            if (!visited.add(current)) {
                throw CatalogException.categoryCycleDetected();
            }
            Category ancestor = categoryRepository.findById(current)
                    .orElseThrow(CatalogException::parentCategoryNotFound);
            current = ancestor.getParentId();
        }
    }
}
