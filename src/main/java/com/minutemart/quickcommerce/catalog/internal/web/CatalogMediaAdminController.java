package com.minutemart.quickcommerce.catalog.internal.web;

import com.minutemart.quickcommerce.catalog.internal.dto.BrandResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.CategoryResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.SkuImageResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.UploadSkuImageRequest;
import com.minutemart.quickcommerce.catalog.internal.enums.MediaOwnerType;
import com.minutemart.quickcommerce.catalog.internal.service.CatalogMediaService;
import com.minutemart.quickcommerce.catalog.internal.service.CatalogMediaTransactions;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import jakarta.validation.Valid;
import java.io.IOException;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/admin/catalog")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class CatalogMediaAdminController {
    private final CatalogMediaService media;
    private final CatalogMediaTransactions transactions;

    @PostMapping(value = "/skus/{skuId}/images", consumes = "multipart/form-data")
    ResponseEntity<ApiResponse<SkuImageResponse>> uploadSku(
            @PathVariable UUID skuId, @RequestPart("file") MultipartFile file,
            @Valid @RequestPart("metadata") UploadSkuImageRequest request) throws IOException {
        try (var input = file.getInputStream()) {
            var attachment = media.upload(MediaOwnerType.SKU, skuId, request.idempotencyKey(), input, request);
            return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                    .body(ApiResponse.success(transactions.imageResponse(skuId, attachment.getImageId()), "SKU image uploaded successfully."));
        }
    }

    @PutMapping(value = "/categories/{categoryId}/image", consumes = "multipart/form-data")
    ResponseEntity<ApiResponse<CategoryResponse>> uploadCategory(
            @PathVariable UUID categoryId, @RequestPart("file") MultipartFile file,
            @RequestParam String idempotencyKey) throws IOException {
        try (var input = file.getInputStream()) {
            media.upload(MediaOwnerType.CATEGORY, categoryId, idempotencyKey, input, null);
            return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                    .body(ApiResponse.success(transactions.categoryResponse(categoryId), "Category image uploaded successfully."));
        }
    }

    @DeleteMapping("/categories/{categoryId}/image")
    ResponseEntity<ApiResponse<Void>> deleteCategory(@PathVariable UUID categoryId) {
        media.clear(MediaOwnerType.CATEGORY, categoryId);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Category image deleted successfully."));
    }

    @PutMapping(value = "/brands/{brandId}/logo", consumes = "multipart/form-data")
    ResponseEntity<ApiResponse<BrandResponse>> uploadBrand(
            @PathVariable UUID brandId, @RequestPart("file") MultipartFile file,
            @RequestParam String idempotencyKey) throws IOException {
        try (var input = file.getInputStream()) {
            media.upload(MediaOwnerType.BRAND, brandId, idempotencyKey, input, null);
            return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                    .body(ApiResponse.success(transactions.brandResponse(brandId), "Brand logo uploaded successfully."));
        }
    }

    @DeleteMapping("/brands/{brandId}/logo")
    ResponseEntity<ApiResponse<Void>> deleteBrand(@PathVariable UUID brandId) {
        media.clear(MediaOwnerType.BRAND, brandId);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Brand logo deleted successfully."));
    }
}
