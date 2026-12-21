package com.minutemart.quickcommerce.pricing.internal.web;

import com.minutemart.quickcommerce.pricing.internal.dto.EndPriceRequest;
import com.minutemart.quickcommerce.pricing.internal.dto.PricePage;
import com.minutemart.quickcommerce.pricing.internal.dto.PriceResponse;
import com.minutemart.quickcommerce.pricing.internal.dto.SchedulePriceRequest;
import com.minutemart.quickcommerce.pricing.internal.service.PricingService;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.shared.security.AuthenticatedAccount;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/pricing/prices")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PricingAdminController {
    private final PricingService pricing;

    @PostMapping
    ResponseEntity<ApiResponse<PriceResponse>> schedule(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody SchedulePriceRequest request) {
        var result = pricing.schedule(request, AuthenticatedAccount.accountId(jwt));
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(result, "Price scheduled."));
    }

    @GetMapping
    ResponseEntity<ApiResponse<PricePage>> list(@RequestParam(required = false) UUID storeId,
            @RequestParam(required = false) UUID skuId, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ok(pricing.list(storeId, skuId, page, size), "Prices retrieved.");
    }

    @GetMapping("/{id}")
    ResponseEntity<ApiResponse<PriceResponse>> get(@PathVariable UUID id) {
        return ok(pricing.get(id), "Price retrieved.");
    }

    @PatchMapping("/{id}/end")
    ResponseEntity<ApiResponse<PriceResponse>> end(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @RequestParam long version, @Valid @RequestBody EndPriceRequest request) {
        var result = pricing.end(id, version, request, AuthenticatedAccount.accountId(jwt));
        return ok(result, "Price ended.");
    }

    private static <T> ResponseEntity<ApiResponse<T>> ok(T data, String message) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate())
                .body(ApiResponse.success(data, message));
    }
}
