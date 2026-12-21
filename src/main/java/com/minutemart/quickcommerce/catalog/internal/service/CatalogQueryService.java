package com.minutemart.quickcommerce.catalog.internal.service;

import com.minutemart.quickcommerce.catalog.api.CatalogSkuApi;
import com.minutemart.quickcommerce.catalog.api.SkuCandidate;
import com.minutemart.quickcommerce.catalog.api.SkuCandidatePage;
import com.minutemart.quickcommerce.catalog.api.SkuCandidateQuery;
import com.minutemart.quickcommerce.catalog.api.SkuSnapshot;
import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.catalog.internal.dto.BrandResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.CategoryResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.PagedResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.ProductComplianceResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.ProductResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.SkuAttributeResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.SkuBarcodeResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.SkuImageResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.SkuResponse;
import com.minutemart.quickcommerce.catalog.internal.entity.AttributeDefinition;
import com.minutemart.quickcommerce.catalog.internal.entity.Product;
import com.minutemart.quickcommerce.catalog.internal.entity.ProductCompliance;
import com.minutemart.quickcommerce.catalog.internal.entity.ProductSku;
import com.minutemart.quickcommerce.catalog.internal.entity.SkuAttribute;
import com.minutemart.quickcommerce.catalog.internal.entity.SkuBarcode;
import com.minutemart.quickcommerce.catalog.internal.entity.SkuImage;
import com.minutemart.quickcommerce.catalog.internal.enums.CatalogStatus;
import com.minutemart.quickcommerce.catalog.internal.enums.ProductStatus;
import com.minutemart.quickcommerce.catalog.internal.exception.CatalogException;
import com.minutemart.quickcommerce.catalog.internal.repository.AttributeDefinitionRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.BrandRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.CatalogCandidateQueries;
import com.minutemart.quickcommerce.catalog.internal.repository.CategoryRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.ProductComplianceRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.ProductRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.ProductSkuRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.SkuAttributeRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.SkuBarcodeRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.SkuImageRepository;
import com.minutemart.quickcommerce.shared.media.MediaUrlResolver;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CatalogQueryService implements CatalogSkuApi {

    private static final int MAX_PAGE_SIZE = 50;
    private static final int MAX_CANDIDATE_LIMIT = 100;
    private static final int MAX_KEYWORD_LENGTH = 100;
    private static final char CURSOR_SEPARATOR = '\u0000';

    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final ProductRepository productRepository;
    private final ProductSkuRepository productSkuRepository;
    private final CatalogCandidateQueries candidates;
    private final SkuImageRepository skuImageRepository;
    private final SkuBarcodeRepository skuBarcodeRepository;
    private final SkuAttributeRepository skuAttributeRepository;
    private final AttributeDefinitionRepository attributeDefinitionRepository;
    private final ProductComplianceRepository productComplianceRepository;
    private final MediaUrlResolver urls;

    public List<CategoryResponse> listActiveCategories() {
        return categoryRepository.findAllByStatusOrderByDisplayOrderAscNameAsc(CatalogStatus.ACTIVE)
                .stream()
                .map(item -> CategoryResponse.from(item, urls))
                .toList();
    }

    public List<BrandResponse> listActiveBrands() {
        return brandRepository.findAllByStatusOrderByNameAsc(CatalogStatus.ACTIVE)
                .stream()
                .map(item -> BrandResponse.from(item, urls))
                .toList();
    }

    public PagedResponse<ProductResponse> listActiveProducts(UUID categoryId, UUID brandId, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        Pageable pageable = PageRequest.of(safePage, safeSize, Sort.by(Sort.Direction.ASC, "name"));

        Page<Product> productPage;
        if (categoryId != null && brandId != null) {
            productPage = productRepository.findAllByStatusAndCategoryIdAndBrandId(
                    ProductStatus.ACTIVE, categoryId, brandId, pageable);
        } else if (categoryId != null) {
            productPage = productRepository.findAllByStatusAndCategoryId(ProductStatus.ACTIVE, categoryId, pageable);
        } else if (brandId != null) {
            productPage = productRepository.findAllByStatusAndBrandId(ProductStatus.ACTIVE, brandId, pageable);
        } else {
            productPage = productRepository.findAllByStatus(ProductStatus.ACTIVE, pageable);
        }

        List<Product> products = productPage.getContent();
        List<UUID> productIds = products.stream().map(Product::getId).toList();
        Map<UUID, List<SkuResponse>> skusByProduct = loadActiveSkusWithDetails(productIds);
        Map<UUID, ProductComplianceResponse> complianceByProduct = loadComplianceByProduct(productIds);

        List<ProductResponse> items = products.stream()
                .map(p -> ProductResponse.from(
                        p,
                        complianceByProduct.get(p.getId()),
                        skusByProduct.getOrDefault(p.getId(), List.of())))
                .toList();

        return PagedResponse.<ProductResponse>builder()
                .items(items)
                .page(productPage.getNumber())
                .size(productPage.getSize())
                .totalElements(productPage.getTotalElements())
                .totalPages(productPage.getTotalPages())
                .build();
    }

    public ProductResponse getActiveProduct(String slugOrId) {
        Product product = findActiveProductBySlugOrId(slugOrId)
                .orElseThrow(CatalogException::productNotFound);
        List<UUID> ids = List.of(product.getId());
        Map<UUID, List<SkuResponse>> skusByProduct = loadActiveSkusWithDetails(ids);
        Map<UUID, ProductComplianceResponse> complianceByProduct = loadComplianceByProduct(ids);
        return ProductResponse.from(
                product,
                complianceByProduct.get(product.getId()),
                skusByProduct.getOrDefault(product.getId(), List.of()));
    }

    @Override
    public Optional<SkuSnapshot> findSku(UUID skuId) {
        if (skuId == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(findSkusByIds(Set.of(skuId)).get(skuId));
    }

    @Override
    public Optional<SkuSnapshot> findSkuByBarcode(String barcode) {
        if (barcode == null || barcode.isBlank()) {
            return Optional.empty();
        }
        return skuBarcodeRepository.findByBarcode(barcode.trim())
                .flatMap(entry -> findSku(entry.getSkuId()));
    }

    @Override
    public Map<UUID, SkuSnapshot> findSkusByIds(Set<UUID> skuIds) {
        if (skuIds == null || skuIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return snapshotsFor(productSkuRepository.findAllById(skuIds));
    }

    @Override
    public SkuCandidatePage findPublishedCandidates(SkuCandidateQuery query) {
        if (query == null || query.limit() < 1 || query.limit() > MAX_CANDIDATE_LIMIT) {
            throw new IllegalArgumentException("Candidate limit must be between 1 and 100.");
        }
        Cursor after = decodeCursor(query.cursor());
        List<SkuSnapshot> rows = candidates.findPublishedCandidates(
                keywordPattern(normalizeKeyword(query.keyword())),
                SkuStatus.ACTIVE,
                ProductStatus.ACTIVE,
                after.productName(),
                after.skuId(),
                PageRequest.of(0, query.limit() + 1));
        boolean hasMore = rows.size() > query.limit();
        List<SkuSnapshot> page = hasMore ? rows.subList(0, query.limit()) : rows;
        List<SkuCandidate> items = page.stream()
                .map(snapshot -> new SkuCandidate(
                        snapshot, encodeCursor(snapshot.productName(), snapshot.id())))
                .toList();
        return new SkuCandidatePage(items, hasMore);
    }

    private Map<UUID, SkuSnapshot> snapshotsFor(List<ProductSku> skus) {
        if (skus.isEmpty()) {
            return Collections.emptyMap();
        }

        Set<UUID> productIds = skus.stream().map(ProductSku::getProductId).collect(Collectors.toSet());
        Map<UUID, Product> productsById = productRepository.findAllById(productIds).stream()
                .collect(Collectors.toMap(Product::getId, Function.identity()));

        List<UUID> foundSkuIds = skus.stream().map(ProductSku::getId).toList();
        Map<UUID, String> primaryImagesBySku = skuImageRepository
                .findAllBySkuIdInOrderByPrimaryImageDescDisplayOrderAsc(foundSkuIds)
                .stream()
                .collect(Collectors.toMap(
                        SkuImage::getSkuId,
                        SkuImage::getImageUrl,
                        (first, ignored) -> first));

        Map<UUID, SkuSnapshot> snapshots = new LinkedHashMap<>();
        for (ProductSku sku : skus) {
            Product product = productsById.get(sku.getProductId());
            if (product == null) {
                continue;
            }
            snapshots.put(sku.getId(), SkuSnapshot.builder()
                    .id(sku.getId())
                    .productId(product.getId())
                    .categoryId(product.getCategoryId())
                    .brandId(product.getBrandId())
                    .skuCode(sku.getSkuCode())
                    .name(sku.getName())
                    .productName(product.getName())
                    .packQuantity(sku.getPackQuantity())
                    .packLengthCm(sku.getPackLengthCm())
                    .packWidthCm(sku.getPackWidthCm())
                    .packHeightCm(sku.getPackHeightCm())
                    .unitOfMeasure(sku.getUnitOfMeasure())
                    .storageType(sku.getStorageType())
                    .perishable(sku.isPerishable())
                    .status(sku.getStatus())
                    .primaryImageUrl(primaryImagesBySku.get(sku.getId()))
                    .build());
        }
        return snapshots;
    }

    @Override
    public boolean existsActiveSku(UUID skuId) {
        return skuId != null && productSkuRepository.existsByIdAndStatus(skuId, SkuStatus.ACTIVE);
    }

    private static String normalizeKeyword(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String normalized = keyword.trim();
        if (normalized.length() > MAX_KEYWORD_LENGTH) {
            throw new IllegalArgumentException("Candidate keyword must be at most 100 characters.");
        }
        return normalized;
    }

    private static String keywordPattern(String keyword) {
        if (keyword == null) {
            return "%";
        }
        StringBuilder pattern = new StringBuilder("%");
        for (char character : keyword.toLowerCase(Locale.ROOT).toCharArray()) {
            if (character == '!' || character == '%' || character == '_') {
                pattern.append('!');
            }
            pattern.append(character);
        }
        return pattern.append('%').toString();
    }

    private record Cursor(String productName, UUID skuId) {
    }

    private static Cursor decodeCursor(String cursor) {
        if (cursor == null || cursor.isBlank()) {
            return new Cursor("", new UUID(0, 0));
        }
        try {
            String raw = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            int separator = raw.lastIndexOf(CURSOR_SEPARATOR);
            if (separator < 0) {
                throw new IllegalArgumentException("Cursor separator is missing.");
            }
            return new Cursor(raw.substring(0, separator), UUID.fromString(raw.substring(separator + 1)));
        } catch (IllegalArgumentException invalid) {
            throw new IllegalArgumentException("Candidate cursor is invalid.");
        }
    }

    private static String encodeCursor(String productName, UUID skuId) {
        String raw = productName + CURSOR_SEPARATOR + skuId;
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(raw.getBytes(StandardCharsets.UTF_8));
    }

    private Optional<Product> findActiveProductBySlugOrId(String slugOrId) {
        if (slugOrId == null || slugOrId.isBlank()) {
            return Optional.empty();
        }
        String trimmed = slugOrId.trim();
        try {
            UUID id = UUID.fromString(trimmed);
            return productRepository.findByIdAndStatus(id, ProductStatus.ACTIVE);
        } catch (IllegalArgumentException ignored) {
            return productRepository.findBySlugAndStatus(trimmed.toLowerCase(Locale.ROOT), ProductStatus.ACTIVE);
        }
    }

    private Map<UUID, ProductComplianceResponse> loadComplianceByProduct(List<UUID> productIds) {
        if (productIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return productComplianceRepository.findAllByProductIdIn(productIds).stream()
                .collect(Collectors.toMap(ProductCompliance::getProductId, ProductComplianceResponse::from));
    }

    private Map<UUID, List<SkuResponse>> loadActiveSkusWithDetails(List<UUID> productIds) {
        if (productIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<ProductSku> skus = productSkuRepository
                .findAllByProductIdInAndStatusOrderByCreatedAtAsc(productIds, SkuStatus.ACTIVE);
        if (skus.isEmpty()) {
            return Collections.emptyMap();
        }

        List<UUID> skuIds = skus.stream().map(ProductSku::getId).toList();
        Map<UUID, List<SkuImageResponse>> imagesBySku = skuImageRepository
                .findAllBySkuIdInOrderByPrimaryImageDescDisplayOrderAsc(skuIds)
                .stream()
                .collect(Collectors.groupingBy(
                        SkuImage::getSkuId,
                        Collectors.mapping(item -> SkuImageResponse.from(item, urls), Collectors.toList())));

        Map<UUID, List<SkuBarcodeResponse>> barcodesBySku = skuBarcodeRepository
                .findAllBySkuIdInOrderByCreatedAtAsc(skuIds)
                .stream()
                .collect(Collectors.groupingBy(
                        SkuBarcode::getSkuId,
                        Collectors.mapping(SkuBarcodeResponse::from, Collectors.toList())));

        List<SkuAttribute> skuAttributes = skuAttributeRepository.findAllBySkuIdIn(skuIds);
        Map<UUID, List<SkuAttributeResponse>> attributesBySku = mapAttributesBySku(skuAttributes);

        return skus.stream()
                .collect(Collectors.groupingBy(
                        ProductSku::getProductId,
                        Collectors.mapping(
                                sku -> SkuResponse.from(
                                        sku,
                                        imagesBySku.getOrDefault(sku.getId(), List.of()),
                                        barcodesBySku.getOrDefault(sku.getId(), List.of()),
                                        attributesBySku.getOrDefault(sku.getId(), List.of())),
                                Collectors.toList())));
    }

    private Map<UUID, List<SkuAttributeResponse>> mapAttributesBySku(List<SkuAttribute> skuAttributes) {
        if (skuAttributes.isEmpty()) {
            return Collections.emptyMap();
        }
        Set<UUID> definitionIds = skuAttributes.stream()
                .map(SkuAttribute::getAttributeId)
                .collect(Collectors.toSet());
        Map<UUID, AttributeDefinition> definitionsById = attributeDefinitionRepository.findAllById(definitionIds)
                .stream()
                .collect(Collectors.toMap(AttributeDefinition::getId, Function.identity()));

        return skuAttributes.stream()
                .filter(attr -> definitionsById.containsKey(attr.getAttributeId()))
                .collect(Collectors.groupingBy(
                        SkuAttribute::getSkuId,
                        Collectors.mapping(
                                attr -> SkuAttributeResponse.from(attr, definitionsById.get(attr.getAttributeId())),
                                Collectors.toList())));
    }
}
