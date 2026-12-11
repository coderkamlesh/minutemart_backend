package com.minutemart.quickcommerce.catalog.internal.web;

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
import com.minutemart.quickcommerce.catalog.internal.service.CatalogAdminService;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/catalog")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class CatalogAdminController {

    private final CatalogAdminService catalogAdminService;

    @PostMapping("/categories")
    ResponseEntity<ApiResponse<CategoryResponse>> createCategory(
            @Valid @RequestBody UpsertCategoryRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(
                        catalogAdminService.createCategory(request),
                        "Category created successfully."));
    }

    @PutMapping("/categories/{categoryId}")
    ResponseEntity<ApiResponse<CategoryResponse>> updateCategory(
            @PathVariable UUID categoryId,
            @Valid @RequestBody UpsertCategoryRequest request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(
                        catalogAdminService.updateCategory(categoryId, request),
                        "Category updated successfully."));
    }

    @PostMapping("/brands")
    ResponseEntity<ApiResponse<BrandResponse>> createBrand(
            @Valid @RequestBody UpsertBrandRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(
                        catalogAdminService.createBrand(request),
                        "Brand created successfully."));
    }

    @PutMapping("/brands/{brandId}")
    ResponseEntity<ApiResponse<BrandResponse>> updateBrand(
            @PathVariable UUID brandId,
            @Valid @RequestBody UpsertBrandRequest request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(
                        catalogAdminService.updateBrand(brandId, request),
                        "Brand updated successfully."));
    }

    @PostMapping("/products")
    ResponseEntity<ApiResponse<ProductResponse>> createProduct(
            @Valid @RequestBody UpsertProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(
                        catalogAdminService.createProduct(request),
                        "Product created successfully."));
    }

    @PutMapping("/products/{productId}")
    ResponseEntity<ApiResponse<ProductResponse>> updateProduct(
            @PathVariable UUID productId,
            @Valid @RequestBody UpsertProductRequest request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(
                        catalogAdminService.updateProduct(productId, request),
                        "Product updated successfully."));
    }

    @PostMapping("/products/{productId}/skus")
    ResponseEntity<ApiResponse<SkuResponse>> createSku(
            @PathVariable UUID productId,
            @Valid @RequestBody UpsertSkuRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(
                        catalogAdminService.createSku(productId, request),
                        "Product SKU created successfully."));
    }

    @PutMapping("/skus/{skuId}")
    ResponseEntity<ApiResponse<SkuResponse>> updateSku(
            @PathVariable UUID skuId,
            @Valid @RequestBody UpsertSkuRequest request) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(
                        catalogAdminService.updateSku(skuId, request),
                        "Product SKU updated successfully."));
    }

    @PostMapping(value = "/skus/{skuId}/images", consumes = "application/json")
    ResponseEntity<ApiResponse<SkuImageResponse>> addSkuImage(
            @PathVariable UUID skuId,
            @Valid @RequestBody AddSkuImageRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(
                        catalogAdminService.addSkuImage(skuId, request),
                        "SKU image added successfully."));
    }

    @DeleteMapping("/skus/{skuId}/images/{imageId}")
    ResponseEntity<ApiResponse<Void>> deleteSkuImage(
            @PathVariable UUID skuId,
            @PathVariable UUID imageId) {
        catalogAdminService.deleteSkuImage(skuId, imageId);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("SKU image deleted successfully."));
    }
}
