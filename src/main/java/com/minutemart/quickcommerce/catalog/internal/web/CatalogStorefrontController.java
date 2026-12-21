package com.minutemart.quickcommerce.catalog.internal.web;

import com.minutemart.quickcommerce.catalog.internal.dto.BrandResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.CategoryResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.PagedResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.ProductResponse;
import com.minutemart.quickcommerce.catalog.internal.service.CatalogQueryService;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/catalog")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class CatalogStorefrontController {

    private final CatalogQueryService catalogQueryService;

    @GetMapping("/categories")
    ResponseEntity<ApiResponse<List<CategoryResponse>>> listCategories() {
        return ResponseEntity.ok(ApiResponse.success(
                catalogQueryService.listActiveCategories(),
                "Categories fetched successfully."));
    }

    @GetMapping("/brands")
    ResponseEntity<ApiResponse<List<BrandResponse>>> listBrands() {
        return ResponseEntity.ok(ApiResponse.success(
                catalogQueryService.listActiveBrands(),
                "Brands fetched successfully."));
    }

    @GetMapping("/products")
    ResponseEntity<ApiResponse<PagedResponse<ProductResponse>>> listProducts(
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) UUID brandId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ResponseEntity.ok(ApiResponse.success(
                catalogQueryService.listActiveProducts(categoryId, brandId, page, size),
                "Products fetched successfully."));
    }

    @GetMapping("/products/{slugOrId}")
    ResponseEntity<ApiResponse<ProductResponse>> getProduct(@PathVariable String slugOrId) {
        return ResponseEntity.ok(ApiResponse.success(
                catalogQueryService.getActiveProduct(slugOrId),
                "Product fetched successfully."));
    }
}
