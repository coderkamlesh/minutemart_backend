package com.minutemart.quickcommerce.catalog.internal.service;

import com.minutemart.quickcommerce.catalog.internal.dto.AddSkuBarcodeRequest;
import com.minutemart.quickcommerce.catalog.internal.dto.AttributeDefinitionResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.CreateAttributeDefinitionRequest;
import com.minutemart.quickcommerce.catalog.internal.dto.ProductComplianceResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.SkuAttributeResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.SkuBarcodeResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.UpsertProductComplianceRequest;
import com.minutemart.quickcommerce.catalog.internal.dto.UpsertSkuAttributesRequest;
import com.minutemart.quickcommerce.catalog.internal.entity.AttributeDefinition;
import com.minutemart.quickcommerce.catalog.internal.entity.Product;
import com.minutemart.quickcommerce.catalog.internal.entity.ProductCompliance;
import com.minutemart.quickcommerce.catalog.internal.entity.ProductSku;
import com.minutemart.quickcommerce.catalog.internal.entity.SkuAttribute;
import com.minutemart.quickcommerce.catalog.internal.entity.SkuBarcode;
import com.minutemart.quickcommerce.catalog.internal.enums.AttributeDataType;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional
public class CatalogExtendedAdminService {

    private final CategoryRepository categoryRepository;
    private final ProductRepository productRepository;
    private final ProductSkuRepository productSkuRepository;
    private final SkuBarcodeRepository skuBarcodeRepository;
    private final AttributeDefinitionRepository attributeDefinitionRepository;
    private final SkuAttributeRepository skuAttributeRepository;
    private final ProductComplianceRepository productComplianceRepository;

    public SkuBarcodeResponse addSkuBarcode(UUID skuId, AddSkuBarcodeRequest request) {
        if (!productSkuRepository.existsById(skuId)) {
            throw CatalogException.skuNotFound();
        }
        String normalized = request.barcode().trim();
        if (skuBarcodeRepository.existsByBarcode(normalized)) {
            throw CatalogException.skuBarcodeExists();
        }

        SkuBarcode barcode = new SkuBarcode(skuId, normalized, request.barcodeType(), Instant.now());
        return SkuBarcodeResponse.from(skuBarcodeRepository.saveAndFlush(barcode));
    }

    public void deleteSkuBarcode(UUID skuId, UUID barcodeId) {
        SkuBarcode barcode = skuBarcodeRepository.findByIdAndSkuId(barcodeId, skuId)
                .orElseThrow(CatalogException::skuBarcodeNotFound);
        skuBarcodeRepository.delete(barcode);
        skuBarcodeRepository.flush();
    }

    public AttributeDefinitionResponse createAttributeDefinition(
            UUID categoryId, CreateAttributeDefinitionRequest request) {
        if (!categoryRepository.existsById(categoryId)) {
            throw CatalogException.categoryNotFound();
        }
        String name = request.name().trim();
        if (attributeDefinitionRepository.existsByCategoryIdAndNameIgnoreCase(categoryId, name)) {
            throw CatalogException.attributeDefinitionExists();
        }

        AttributeDefinition definition = new AttributeDefinition(
                categoryId, name, request.dataType(), request.unit(), Instant.now());
        return AttributeDefinitionResponse.from(attributeDefinitionRepository.saveAndFlush(definition));
    }

    @Transactional(readOnly = true)
    public List<AttributeDefinitionResponse> listAttributeDefinitions(UUID categoryId) {
        if (!categoryRepository.existsById(categoryId)) {
            throw CatalogException.categoryNotFound();
        }
        return attributeDefinitionRepository.findAllByCategoryIdOrderByNameAsc(categoryId)
                .stream()
                .map(AttributeDefinitionResponse::from)
                .toList();
    }

    public void deleteAttributeDefinition(UUID categoryId, UUID attributeId) {
        AttributeDefinition definition = attributeDefinitionRepository.findByIdAndCategoryId(attributeId, categoryId)
                .orElseThrow(CatalogException::attributeDefinitionNotFound);
        if (skuAttributeRepository.existsByAttributeId(attributeId)) {
            throw CatalogException.attributeInUse();
        }
        attributeDefinitionRepository.delete(definition);
        attributeDefinitionRepository.flush();
    }

    public List<SkuAttributeResponse> upsertSkuAttributes(UUID skuId, UpsertSkuAttributesRequest request) {
        ProductSku sku = productSkuRepository.findByIdForUpdate(skuId)
                .orElseThrow(CatalogException::skuNotFound);
        Product product = productRepository.findById(sku.getProductId())
                .orElseThrow(CatalogException::productNotFound);

        Set<UUID> requestedDefIds = request.attributes().stream()
                .map(UpsertSkuAttributesRequest.AttributeValueEntry::attributeId)
                .collect(Collectors.toSet());

        Map<UUID, AttributeDefinition> definitionsById = attributeDefinitionRepository.findAllById(requestedDefIds)
                .stream()
                .collect(Collectors.toMap(AttributeDefinition::getId, Function.identity()));

        Instant now = Instant.now();
        List<SkuAttributeResponse> responses = new ArrayList<>();

        for (UpsertSkuAttributesRequest.AttributeValueEntry entry : request.attributes()) {
            AttributeDefinition definition = definitionsById.get(entry.attributeId());
            if (definition == null) {
                throw CatalogException.attributeDefinitionNotFound();
            }
            if (!definition.getCategoryId().equals(product.getCategoryId())) {
                throw CatalogException.attributeCategoryMismatch();
            }
            String validatedValue = validateAndNormalizeValue(entry.value(), definition.getDataType());

            SkuAttribute skuAttribute = skuAttributeRepository
                    .findBySkuIdAndAttributeId(skuId, definition.getId())
                    .map(existing -> {
                        existing.updateValue(validatedValue, now);
                        return existing;
                    })
                    .orElseGet(() -> new SkuAttribute(skuId, definition.getId(), validatedValue, now));

            SkuAttribute saved = skuAttributeRepository.saveAndFlush(skuAttribute);
            responses.add(SkuAttributeResponse.from(saved, definition));
        }

        return responses;
    }

    public ProductComplianceResponse upsertProductCompliance(UUID productId, UpsertProductComplianceRequest request) {
        productRepository.findByIdForUpdate(productId)
                .orElseThrow(CatalogException::productNotFound);

        Instant now = Instant.now();
        ProductCompliance compliance = productComplianceRepository.findByProductId(productId)
                .map(existing -> {
                    existing.update(
                            request.licenseNumber(),
                            request.ingredients(),
                            request.allergens(),
                            request.nutritionalInformation(),
                            request.storageInstructions(),
                            request.warnings(),
                            now);
                    return existing;
                })
                .orElseGet(() -> new ProductCompliance(
                        productId,
                        request.licenseNumber(),
                        request.ingredients(),
                        request.allergens(),
                        request.nutritionalInformation(),
                        request.storageInstructions(),
                        request.warnings(),
                        now));

        return ProductComplianceResponse.from(productComplianceRepository.saveAndFlush(compliance));
    }

    private static String validateAndNormalizeValue(String rawValue, AttributeDataType dataType) {
        String trimmed = rawValue.trim();
        return switch (dataType) {
            case STRING, ENUM -> trimmed;
            case NUMBER -> {
                try {
                    yield new BigDecimal(trimmed).stripTrailingZeros().toPlainString();
                } catch (NumberFormatException ex) {
                    throw CatalogException.invalidAttributeValue();
                }
            }
            case BOOLEAN -> {
                String lower = trimmed.toLowerCase(Locale.ROOT);
                if (!lower.equals("true") && !lower.equals("false")) {
                    throw CatalogException.invalidAttributeValue();
                }
                yield lower;
            }
        };
    }
}
