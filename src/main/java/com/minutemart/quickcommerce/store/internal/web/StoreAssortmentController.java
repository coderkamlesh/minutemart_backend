package com.minutemart.quickcommerce.store.internal.web;

import static com.minutemart.quickcommerce.store.internal.web.StoreManagementWeb.actor;
import static com.minutemart.quickcommerce.store.internal.web.StoreManagementWeb.ok;

import com.minutemart.quickcommerce.store.internal.dto.AddAssortmentRequest;
import com.minutemart.quickcommerce.store.internal.dto.AssortmentPage;
import com.minutemart.quickcommerce.store.internal.dto.AssortmentResponse;
import com.minutemart.quickcommerce.store.internal.dto.StockLevels;
import com.minutemart.quickcommerce.store.internal.service.StoreAssortmentService;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/stores/{storeId}/assortment")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class StoreAssortmentController {
    private final StoreAssortmentService assortment;

    @PostMapping
    ResponseEntity<ApiResponse<AssortmentResponse>> add(@PathVariable UUID storeId, @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody AddAssortmentRequest request) {
        var result = assortment.add(storeId, actor(jwt), request);
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(result, "SKU added to store assortment."));
    }

    @GetMapping
    ResponseEntity<ApiResponse<AssortmentPage>> list(@PathVariable UUID storeId, @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) Boolean listed, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ok(assortment.list(storeId, actor(jwt), listed, page, size), "Store assortment retrieved.");
    }

    @GetMapping("/{skuId}")
    ResponseEntity<ApiResponse<AssortmentResponse>> get(@PathVariable UUID storeId, @PathVariable UUID skuId,
            @AuthenticationPrincipal Jwt jwt) {
        return ok(assortment.get(storeId, actor(jwt), skuId), "Assortment item retrieved.");
    }

    @PutMapping("/{skuId}/levels")
    ResponseEntity<ApiResponse<AssortmentResponse>> update(@PathVariable UUID storeId, @PathVariable UUID skuId,
            @AuthenticationPrincipal Jwt jwt, @RequestParam long version, @Valid @RequestBody StockLevels levels) {
        return ok(assortment.update(storeId, actor(jwt), skuId, version, levels), "Stock levels updated.");
    }

    @PatchMapping("/{skuId}/list")
    ResponseEntity<ApiResponse<AssortmentResponse>> enable(@PathVariable UUID storeId, @PathVariable UUID skuId,
            @AuthenticationPrincipal Jwt jwt, @RequestParam long version) {
        return ok(assortment.changeListing(storeId, actor(jwt), skuId, version, true), "SKU listed.");
    }

    @PatchMapping("/{skuId}/unlist")
    ResponseEntity<ApiResponse<AssortmentResponse>> disable(@PathVariable UUID storeId, @PathVariable UUID skuId,
            @AuthenticationPrincipal Jwt jwt, @RequestParam long version) {
        return ok(assortment.changeListing(storeId, actor(jwt), skuId, version, false), "SKU unlisted.");
    }
}
