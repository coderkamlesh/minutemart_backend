package com.minutemart.quickcommerce.store.internal.web;

import static com.minutemart.quickcommerce.store.internal.web.StoreManagementWeb.actor;
import static com.minutemart.quickcommerce.store.internal.web.StoreManagementWeb.ok;

import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.store.internal.dto.CancelReplenishmentRequest;
import com.minutemart.quickcommerce.store.internal.dto.CreateReplenishmentRequest;
import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentChange;
import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentDetails;
import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentDraft;
import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentPage;
import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentSummary;
import com.minutemart.quickcommerce.store.internal.enums.ReplenishmentStatus;
import com.minutemart.quickcommerce.store.internal.service.ReplenishmentQuery;
import com.minutemart.quickcommerce.store.internal.service.ReplenishmentService;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/stores/{storeId}/replenishment-requests")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ReplenishmentController {
    private final ReplenishmentService service;
    private final ReplenishmentQuery query;

    @PostMapping
    ResponseEntity<ApiResponse<ReplenishmentDetails>> create(@PathVariable UUID storeId,
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateReplenishmentRequest input) {
        var result = service.create(storeId, actor(jwt), input);
        if (!result.created()) {
            return ok(result.details(), "Replenishment request retrieved.");
        }
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(result.details(), "Replenishment draft created."));
    }

    @GetMapping
    ResponseEntity<ApiResponse<ReplenishmentPage>> list(@PathVariable UUID storeId, @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) ReplenishmentStatus status, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ok(query.list(storeId, actor(jwt), status, page, size), "Replenishment requests retrieved.");
    }

    @GetMapping("/{id}")
    ResponseEntity<ApiResponse<ReplenishmentDetails>> get(@PathVariable UUID storeId, @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt) {
        return ok(query.get(storeId, actor(jwt), id), "Replenishment request retrieved.");
    }

    @GetMapping("/{id}/history")
    ResponseEntity<ApiResponse<List<ReplenishmentChange>>> history(@PathVariable UUID storeId, @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt) {
        return ok(query.history(storeId, actor(jwt), id), "Replenishment history retrieved.");
    }

    @PutMapping("/{id}")
    ResponseEntity<ApiResponse<ReplenishmentDetails>> replace(@PathVariable UUID storeId, @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt, @RequestParam long version, @Valid @RequestBody ReplenishmentDraft draft) {
        return ok(service.replace(storeId, actor(jwt), id, version, draft), "Replenishment draft updated.");
    }

    @PatchMapping("/{id}/submit")
    ResponseEntity<ApiResponse<ReplenishmentDetails>> submit(@PathVariable UUID storeId, @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt, @RequestParam long version) {
        return ok(service.submit(storeId, actor(jwt), id, version), "Replenishment request submitted.");
    }

    @PatchMapping("/{id}/cancel")
    ResponseEntity<ApiResponse<ReplenishmentSummary>> cancel(@PathVariable UUID storeId, @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt, @RequestParam long version,
            @Valid @RequestBody CancelReplenishmentRequest input) {
        return ok(service.cancel(storeId, actor(jwt), id, version, input.reason()), "Replenishment request cancelled.");
    }
}
