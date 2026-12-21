package com.minutemart.quickcommerce.catalog.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.catalog.api.StorageType;
import com.minutemart.quickcommerce.catalog.api.UnitOfMeasure;
import com.minutemart.quickcommerce.catalog.internal.dto.AddSkuBarcodeRequest;
import com.minutemart.quickcommerce.catalog.internal.dto.ProductComplianceResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.SkuAttributeResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.UpsertProductComplianceRequest;
import com.minutemart.quickcommerce.catalog.internal.dto.UpsertSkuAttributesRequest;
import com.minutemart.quickcommerce.catalog.internal.entity.AttributeDefinition;
import com.minutemart.quickcommerce.catalog.internal.entity.Product;
import com.minutemart.quickcommerce.catalog.internal.entity.ProductCompliance;
import com.minutemart.quickcommerce.catalog.internal.entity.ProductSku;
import com.minutemart.quickcommerce.catalog.internal.entity.SkuAttribute;
import com.minutemart.quickcommerce.catalog.internal.enums.AttributeDataType;
import com.minutemart.quickcommerce.catalog.internal.enums.BarcodeType;
import com.minutemart.quickcommerce.catalog.internal.enums.CatalogErrorCode;
import com.minutemart.quickcommerce.catalog.internal.enums.ProductStatus;
import com.minutemart.quickcommerce.catalog.internal.enums.ProductType;
import com.minutemart.quickcommerce.catalog.internal.exception.CatalogException;
import com.minutemart.quickcommerce.catalog.internal.repository.AttributeDefinitionRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.CategoryRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.ProductComplianceRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.ProductRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.ProductSkuRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.SkuAttributeRepository;
import com.minutemart.quickcommerce.catalog.internal.repository.SkuBarcodeRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.util.ReflectionTestUtils;

class CatalogExtendedAdminServiceTest {

    private CategoryRepository categoryRepository;
    private ProductRepository productRepository;
    private ProductSkuRepository productSkuRepository;
    private SkuBarcodeRepository skuBarcodeRepository;
    private AttributeDefinitionRepository attributeDefinitionRepository;
    private SkuAttributeRepository skuAttributeRepository;
    private ProductComplianceRepository productComplianceRepository;
    private CatalogExtendedAdminService service;

    @BeforeEach
    void setUp() {
        categoryRepository = mock(CategoryRepository.class);
        productRepository = mock(ProductRepository.class);
        productSkuRepository = mock(ProductSkuRepository.class);
        skuBarcodeRepository = mock(SkuBarcodeRepository.class);
        attributeDefinitionRepository = mock(AttributeDefinitionRepository.class);
        skuAttributeRepository = mock(SkuAttributeRepository.class);
        productComplianceRepository = mock(ProductComplianceRepository.class);
        service = new CatalogExtendedAdminService(
                categoryRepository,
                productRepository,
                productSkuRepository,
                skuBarcodeRepository,
                attributeDefinitionRepository,
                skuAttributeRepository,
                productComplianceRepository);
    }

    @Test
    void addSkuBarcodeRejectsDuplicateBarcode() {
        UUID skuId = UUID.randomUUID();
        when(productSkuRepository.existsById(skuId)).thenReturn(true);
        when(skuBarcodeRepository.existsByBarcode("8901262010012")).thenReturn(true);

        assertThatThrownBy(() -> service.addSkuBarcode(
                skuId, new AddSkuBarcodeRequest("8901262010012", BarcodeType.EAN13)))
                .isInstanceOf(CatalogException.class)
                .satisfies(ex -> {
                    CatalogException ce = (CatalogException) ex;
                    assertThat(ce.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ce.getCode()).isEqualTo(CatalogErrorCode.SKU_BARCODE_EXISTS);
                });
    }

    @Test
    void deleteAttributeDefinitionRejectsWhenInUse() {
        UUID categoryId = UUID.randomUUID();
        UUID attrId = UUID.randomUUID();
        AttributeDefinition def = new AttributeDefinition(
                categoryId, "Fat Content", AttributeDataType.NUMBER, "%", Instant.now());
        ReflectionTestUtils.setField(def, "id", attrId);

        when(attributeDefinitionRepository.findByIdAndCategoryId(attrId, categoryId)).thenReturn(Optional.of(def));
        when(skuAttributeRepository.existsByAttributeId(attrId)).thenReturn(true);

        assertThatThrownBy(() -> service.deleteAttributeDefinition(categoryId, attrId))
                .isInstanceOf(CatalogException.class)
                .satisfies(ex -> {
                    CatalogException ce = (CatalogException) ex;
                    assertThat(ce.getStatus()).isEqualTo(HttpStatus.CONFLICT);
                    assertThat(ce.getCode()).isEqualTo(CatalogErrorCode.ATTRIBUTE_IN_USE);
                });
    }

    @Test
    void upsertSkuAttributesValidatesCategoryAndDataType() {
        UUID categoryId = UUID.randomUUID();
        UUID productId = UUID.randomUUID();
        UUID skuId = UUID.randomUUID();
        UUID attrId = UUID.randomUUID();

        Product product = new Product(
                categoryId, null, "Amul Taaza", "amul-taaza", null,
                ProductType.FRESH, "Amul", "IN", null, ProductStatus.ACTIVE, Instant.now());
        ReflectionTestUtils.setField(product, "id", productId);

        ProductSku sku = new ProductSku(
                productId, "AMUL-500", "Amul 500ml", new BigDecimal("500"), UnitOfMeasure.ML,
                null, null, 2, StorageType.CHILLED, true, SkuStatus.ACTIVE, Instant.now());
        ReflectionTestUtils.setField(sku, "id", skuId);

        AttributeDefinition numDef = new AttributeDefinition(
                categoryId, "Fat Content", AttributeDataType.NUMBER, "%", Instant.now());
        ReflectionTestUtils.setField(numDef, "id", attrId);

        when(productSkuRepository.findByIdForUpdate(skuId)).thenReturn(Optional.of(sku));
        when(productRepository.findById(productId)).thenReturn(Optional.of(product));
        when(attributeDefinitionRepository.findAllById(Set.of(attrId))).thenReturn(List.of(numDef));
        when(skuAttributeRepository.findBySkuIdAndAttributeId(skuId, attrId)).thenReturn(Optional.empty());
        when(skuAttributeRepository.saveAndFlush(any(SkuAttribute.class))).thenAnswer(inv -> inv.getArgument(0));

        List<SkuAttributeResponse> valid = service.upsertSkuAttributes(
                skuId,
                new UpsertSkuAttributesRequest(List.of(
                        new UpsertSkuAttributesRequest.AttributeValueEntry(attrId, "3.00"))));

        assertThat(valid).hasSize(1);
        assertThat(valid.getFirst().value()).isEqualTo("3");

        assertThatThrownBy(() -> service.upsertSkuAttributes(
                skuId,
                new UpsertSkuAttributesRequest(List.of(
                        new UpsertSkuAttributesRequest.AttributeValueEntry(attrId, "not-a-number")))))
                .isInstanceOf(CatalogException.class)
                .satisfies(ex -> {
                    CatalogException ce = (CatalogException) ex;
                    assertThat(ce.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST);
                    assertThat(ce.getCode()).isEqualTo(CatalogErrorCode.INVALID_ATTRIBUTE_VALUE);
                });
    }

    @Test
    void upsertProductComplianceCreatesComplianceRecord() {
        UUID productId = UUID.randomUUID();
        Product product = new Product(
                UUID.randomUUID(), null, "Amul Taaza", "amul-taaza", null,
                ProductType.FRESH, "Amul", "IN", null, ProductStatus.ACTIVE, Instant.now());
        ReflectionTestUtils.setField(product, "id", productId);

        when(productRepository.findByIdForUpdate(productId)).thenReturn(Optional.of(product));
        when(productComplianceRepository.findByProductId(productId)).thenReturn(Optional.empty());
        when(productComplianceRepository.saveAndFlush(any(ProductCompliance.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        UpsertProductComplianceRequest request = UpsertProductComplianceRequest.builder()
                .licenseNumber("10012021000071")
                .ingredients("Pasteurized Toned Milk")
                .allergens("Contains Milk")
                .nutritionalInformation(Map.of("energy", "58 kcal", "protein", "3.0 g"))
                .storageInstructions("Keep refrigerated at 4C")
                .build();

        ProductComplianceResponse response = service.upsertProductCompliance(productId, request);

        assertThat(response.productId()).isEqualTo(productId);
        assertThat(response.licenseNumber()).isEqualTo("10012021000071");
        assertThat(response.nutritionalInformation()).containsEntry("energy", "58 kcal");
    }
}
