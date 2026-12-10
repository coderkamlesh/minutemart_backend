package com.minutemart.quickcommerce.catalog.internal.web;

import com.minutemart.quickcommerce.catalog.api.SkuSnapshot;
import com.minutemart.quickcommerce.catalog.internal.dto.AddSkuBarcodeRequest;
import com.minutemart.quickcommerce.catalog.internal.dto.AttributeDefinitionResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.CreateAttributeDefinitionRequest;
import com.minutemart.quickcommerce.catalog.internal.dto.ProductComplianceResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.SkuAttributeResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.SkuBarcodeResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.UpsertProductComplianceRequest;
import com.minutemart.quickcommerce.catalog.internal.dto.UpsertSkuAttributesRequest;
import com.minutemart.quickcommerce.catalog.internal.exception.CatalogException;
import com.minutemart.quickcommerce.catalog.internal.service.CatalogExtendedAdminService;
import com.minutemart.quickcommerce.catalog.internal.service.CatalogQueryService;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/catalog")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class CatalogExtendedAdminController {

    private final CatalogExtendedAdminService catalogExtendedAdminService;
    private final CatalogQueryService catalogQueryService;

    @PostMapping("/skus/{skuId}/barcodes")
    ResponseEntity<ApiResponse<SkuBarcodeResponse>> addSkuBarcode(
            @PathVariable UUID skuId,
            @Valid @RequestBody AddSkuBarcodeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(
                        catalogExtendedAdminService.addSkuBarcode(skuId, request),
                        "SKU barcode added successfully."));
    }

    @DeleteMapping("/skus/{skuId}/barcodes/{barcodeId}")
    ResponseEntity<ApiResponse<Void>> deleteSkuBarcode(
            @PathVariable UUID skuId,
            @PathVariable UUID barcodeId) {
        catalogExtendedAdminService.deleteSkuBarcode(skuId, barcodeId);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("SKU barcode deleted successfully."));
    }

    @GetMapping("/skus/by-barcode/{barcode}")
    ResponseEntity<ApiResponse<SkuSnapshot>> findSkuByBarcode(@PathVariable String barcode) {
        SkuSnapshot snapshot = catalogQueryService.findSkuByBarcode(barcode)
                .orElseThrow(CatalogException::skuNotFound);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(snapshot, "SKU fetched successfully."));
    }

    @PostMapping("/categories/{categoryId}/attributes")
    ResponseEntity<ApiResponse<AttributeDefinitionResponse>> createAttributeDefinition(
            @PathVariable UUID categoryId,
            @Valid @RequestBody CreateAttributeDefinitionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(
                        catalogExtendedAdminService.createAttributeDefinition(categoryId, request),
                        "Attribute definition created successfully."));
    }

    @GetMapping("/categories/{categoryId}/attributes")
    ResponseEntity<ApiResponse<List<AttributeDefinitionResponse>>> listAttributeDefinitions(
            @PathVariable UUID categoryId) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(
                        catalogExtendedAdminService.listAttributeDefinitions(categoryId),
                        "Attribute definitions fetched successfully."));
    }

    @DeleteMapping("/categories/{categoryId}/attributes/{attributeId}")
    ResponseEntity<ApiResponse<Void>> deleteAttributeDefinition(
            @PathVariable UUID categoryId,
            @PathVariable UUID attributeId) {
        catalogExtendedAdminService.deleteAttributeDefinition(categoryId, attributeId);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Attribute definition deleted successfully."));
    }

    @PutMapping("/skus/{skuId}/attributes")
    ResponseEntity<ApiResponse<List<SkuAttributeResponse>>> upsertSkuAttributes(
            @PathVariable UUID skuId,
            @Valid @RequestBody UpsertSkuAttributesRequest request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(
                        catalogExtendedAdminService.upsertSkuAttributes(skuId, request),
                        "SKU attributes updated successfully."));
    }

    @PutMapping("/products/{productId}/compliance")
    ResponseEntity<ApiResponse<ProductComplianceResponse>> upsertProductCompliance(
            @PathVariable UUID productId,
            @Valid @RequestBody UpsertProductComplianceRequest request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(
                        catalogExtendedAdminService.upsertProductCompliance(productId, request),
                        "Product compliance updated successfully."));
    }
}
