package com.minutemart.quickcommerce.promotion.internal.web;

import com.minutemart.quickcommerce.promotion.internal.dto.EndPromotionRequest;
import com.minutemart.quickcommerce.promotion.internal.dto.PromotionHistoryResponse;
import com.minutemart.quickcommerce.promotion.internal.dto.PromotionPage;
import com.minutemart.quickcommerce.promotion.internal.dto.PromotionResponse;
import com.minutemart.quickcommerce.promotion.internal.dto.SchedulePromotionRequest;
import com.minutemart.quickcommerce.promotion.internal.enums.PromotionStatus;
import com.minutemart.quickcommerce.promotion.internal.service.PromotionService;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.shared.security.AuthenticatedAccount;
import jakarta.validation.Valid;
import java.util.List;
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
@RequestMapping("/api/v1/admin/promotions")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PromotionAdminController {
    private final PromotionService promotionService;

    @PostMapping
    ResponseEntity<ApiResponse<PromotionResponse>> schedule(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody SchedulePromotionRequest request) {
        var result = promotionService.schedule(request, AuthenticatedAccount.accountId(jwt));
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(result, "Promotion scheduled."));
    }

    @GetMapping
    ResponseEntity<ApiResponse<PromotionPage>> list(@RequestParam(required = false) UUID storeId,
            @RequestParam(required = false) UUID skuId, @RequestParam(required = false) PromotionStatus status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ok(promotionService.list(storeId, skuId, status, page, size), "Promotions retrieved.");
    }

    @GetMapping("/{id}")
    ResponseEntity<ApiResponse<PromotionResponse>> get(@PathVariable UUID id) {
        return ok(promotionService.get(id), "Promotion retrieved.");
    }

    @GetMapping("/{id}/history")
    ResponseEntity<ApiResponse<List<PromotionHistoryResponse>>> history(@PathVariable UUID id) {
        return ok(promotionService.history(id), "Promotion history retrieved.");
    }

    @PatchMapping("/{id}/end")
    ResponseEntity<ApiResponse<PromotionResponse>> end(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @RequestParam long version, @Valid @RequestBody EndPromotionRequest request) {
        var result = promotionService.end(id, version, request, AuthenticatedAccount.accountId(jwt));
        return ok(result, "Promotion ended.");
    }

    @PatchMapping("/{id}/disable")
    ResponseEntity<ApiResponse<PromotionResponse>> disable(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @RequestParam long version) {
        var result = promotionService.disable(id, version, AuthenticatedAccount.accountId(jwt));
        return ok(result, "Promotion disabled.");
    }

    private static <T> ResponseEntity<ApiResponse<T>> ok(T data, String message) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate())
                .body(ApiResponse.success(data, message));
    }
}
