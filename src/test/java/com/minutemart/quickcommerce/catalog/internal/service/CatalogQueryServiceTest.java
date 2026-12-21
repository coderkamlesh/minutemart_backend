package com.minutemart.quickcommerce.catalog.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.minutemart.quickcommerce.catalog.api.SkuSnapshot;
import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.catalog.api.StorageType;
import com.minutemart.quickcommerce.catalog.api.UnitOfMeasure;
import com.minutemart.quickcommerce.catalog.internal.dto.ProductResponse;
import com.minutemart.quickcommerce.catalog.internal.entity.AttributeDefinition;
import com.minutemart.quickcommerce.catalog.internal.entity.Product;
import com.minutemart.quickcommerce.catalog.internal.entity.ProductCompliance;
import com.minutemart.quickcommerce.catalog.internal.entity.ProductSku;
import com.minutemart.quickcommerce.catalog.internal.entity.SkuAttribute;
import com.minutemart.quickcommerce.catalog.internal.entity.SkuBarcode;
import com.minutemart.quickcommerce.catalog.internal.entity.SkuImage;
import com.minutemart.quickcommerce.catalog.internal.enums.AttributeDataType;
import com.minutemart.quickcommerce.catalog.internal.enums.BarcodeType;
import com.minutemart.quickcommerce.catalog.internal.enums.ProductStatus;
import com.minutemart.quickcommerce.catalog.internal.enums.ProductType;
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
import com.minutemart.quickcommerce.shared.media.MediaTestSettings;
import com.minutemart.quickcommerce.shared.media.MediaUrlResolver;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class CatalogQueryServiceTest {

    private ProductRepository productRepository;
    private ProductSkuRepository productSkuRepository;
    private SkuImageRepository skuImageRepository;
    private SkuBarcodeRepository skuBarcodeRepository;
    private SkuAttributeRepository skuAttributeRepository;
    private AttributeDefinitionRepository attributeDefinitionRepository;
    private ProductComplianceRepository productComplianceRepository;
    private CatalogQueryService service;

    @BeforeEach
    void setUp() {
        CategoryRepository categoryRepository = mock(CategoryRepository.class);
        BrandRepository brandRepository = mock(BrandRepository.class);
        productRepository = mock(ProductRepository.class);
        productSkuRepository = mock(ProductSkuRepository.class);
        skuImageRepository = mock(SkuImageRepository.class);
        skuBarcodeRepository = mock(SkuBarcodeRepository.class);
        skuAttributeRepository = mock(SkuAttributeRepository.class);
        attributeDefinitionRepository = mock(AttributeDefinitionRepository.class);
        productComplianceRepository = mock(ProductComplianceRepository.class);
        service = new CatalogQueryService(
                categoryRepository,
                brandRepository,
                productRepository,
                productSkuRepository,
                mock(CatalogCandidateQueries.class),
                skuImageRepository,
                skuBarcodeRepository,
                skuAttributeRepository,
                attributeDefinitionRepository,
                productComplianceRepository,
                new MediaUrlResolver(MediaTestSettings.DIRECT));
    }

    @Test
    void getActiveProductResolvesBySlugWithComplianceImagesBarcodesAndAttributes() {
        UUID categoryId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID skuId = UUID.randomUUID();
        UUID attrDefId = UUID.randomUUID();

        Product product = new Product(
                categoryId, null, "Amul Taaza", "amul-taaza", "Toned milk",
                ProductType.FRESH, "Amul", "IN", null, ProductStatus.ACTIVE, Instant.now());
        ReflectionTestUtils.setField(product, "id", productId);

        ProductCompliance compliance = new ProductCompliance(
                productId, "10012021000071", "Pasteurized Toned Milk", "Milk",
                Map.of("energy", "58 kcal"), "Keep refrigerated", null, Instant.now());

        ProductSku sku = new ProductSku(
                productId, "AMUL-500", "Amul 500ml", new BigDecimal("500"), UnitOfMeasure.ML,
                null, null, 2, StorageType.CHILLED, true, SkuStatus.ACTIVE, Instant.now());
        ReflectionTestUtils.setField(sku, "id", skuId);

        SkuImage image = new SkuImage(skuId, "https://cdn.minutemart.in/amul.jpg", "Front", 0, true, Instant.now());
        ReflectionTestUtils.setField(image, "id", UUID.randomUUID());

        SkuBarcode barcode = new SkuBarcode(skuId, "8901262010012", BarcodeType.EAN13, Instant.now());
        ReflectionTestUtils.setField(barcode, "id", UUID.randomUUID());

        AttributeDefinition fatDef = new AttributeDefinition(
                categoryId, "Fat Content", AttributeDataType.NUMBER, "%", Instant.now());
        ReflectionTestUtils.setField(fatDef, "id", attrDefId);
        SkuAttribute fatAttr = new SkuAttribute(skuId, attrDefId, "3", Instant.now());

        when(productRepository.findBySlugAndStatus("amul-taaza", ProductStatus.ACTIVE))
                .thenReturn(Optional.of(product));
        when(productComplianceRepository.findAllByProductIdIn(List.of(productId)))
                .thenReturn(List.of(compliance));
        when(productSkuRepository.findAllByProductIdInAndStatusOrderByCreatedAtAsc(
                List.of(productId), SkuStatus.ACTIVE)).thenReturn(List.of(sku));
        when(skuImageRepository.findAllBySkuIdInOrderByPrimaryImageDescDisplayOrderAsc(List.of(skuId)))
                .thenReturn(List.of(image));
        when(skuBarcodeRepository.findAllBySkuIdInOrderByCreatedAtAsc(List.of(skuId)))
                .thenReturn(List.of(barcode));
        when(skuAttributeRepository.findAllBySkuIdIn(List.of(skuId))).thenReturn(List.of(fatAttr));
        when(attributeDefinitionRepository.findAllById(Set.of(attrDefId))).thenReturn(List.of(fatDef));

        ProductResponse response = service.getActiveProduct("amul-taaza");

        assertThat(response.id()).isEqualTo(productId);
        assertThat(response.compliance()).isNotNull();
        assertThat(response.compliance().licenseNumber()).isEqualTo("10012021000071");
        assertThat(response.skus()).hasSize(1);
        assertThat(response.skus().getFirst().barcodes()).hasSize(1);
        assertThat(response.skus().getFirst().attributes()).hasSize(1);
        assertThat(response.skus().getFirst().attributes().getFirst().name()).isEqualTo("Fat Content");
    }

    @Test
    void findSkuByBarcodeReturnsSnapshot() {
        UUID categoryId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID skuId = UUID.randomUUID();
        Product product = new Product(
                categoryId, null, "Amul Taaza", "amul-taaza", null,
                ProductType.FRESH, "Amul", "IN", null, ProductStatus.ACTIVE, Instant.now());
        ReflectionTestUtils.setField(product, "id", productId);

        ProductSku sku = new ProductSku(
                productId, "AMUL-500", "Amul 500ml", new BigDecimal("500"), UnitOfMeasure.ML,
                null, null, 2, StorageType.CHILLED, true, SkuStatus.ACTIVE, Instant.now());
        ReflectionTestUtils.setField(sku, "id", skuId);

        SkuBarcode barcode = new SkuBarcode(skuId, "8901262010012", BarcodeType.EAN13, Instant.now());

        when(skuBarcodeRepository.findByBarcode("8901262010012")).thenReturn(Optional.of(barcode));
        when(productSkuRepository.findAllById(Set.of(skuId))).thenReturn(List.of(sku));
        when(productRepository.findAllById(Set.of(productId))).thenReturn(List.of(product));
        when(skuImageRepository.findAllBySkuIdInOrderByPrimaryImageDescDisplayOrderAsc(List.of(skuId)))
                .thenReturn(List.of());

        Optional<SkuSnapshot> snapshot = service.findSkuByBarcode("8901262010012");

        assertThat(snapshot).isPresent();
        assertThat(snapshot.get().skuCode()).isEqualTo("AMUL-500");
        assertThat(snapshot.get().productName()).isEqualTo("Amul Taaza");
    }

    @Test
    void existsActiveSkuDelegatesToRepository() {
        UUID skuId = UUID.randomUUID();
        when(productSkuRepository.existsByIdAndStatus(skuId, SkuStatus.ACTIVE)).thenReturn(true);

        assertThat(service.existsActiveSku(skuId)).isTrue();
        assertThat(service.existsActiveSku(null)).isFalse();
    }
}
