package com.minutemart.quickcommerce.store.internal.web;

import static com.minutemart.quickcommerce.store.internal.web.StoreManagementWeb.actor;
import static com.minutemart.quickcommerce.store.internal.web.StoreManagementWeb.ok;

import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentDetails;
import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentPage;
import com.minutemart.quickcommerce.store.internal.dto.ReviewReplenishmentRequest;
import com.minutemart.quickcommerce.store.internal.service.ReplenishmentReviewService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/warehouses/{warehouseId}/replenishment-requests")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ReplenishmentReviewController {
    private final ReplenishmentReviewService service;

    @GetMapping("/pending")
    ResponseEntity<ApiResponse<ReplenishmentPage>> pending(@PathVariable UUID warehouseId,
            @AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ok(service.pending(warehouseId, actor(jwt), page, size), "Pending requests retrieved.");
    }

    @GetMapping("/{id}")
    ResponseEntity<ApiResponse<ReplenishmentDetails>> get(@PathVariable UUID warehouseId, @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt) {
        return ok(service.get(warehouseId, actor(jwt), id), "Replenishment request retrieved.");
    }

    @PatchMapping("/{id}/review")
    ResponseEntity<ApiResponse<ReplenishmentDetails>> review(@PathVariable UUID warehouseId, @PathVariable UUID id,
            @AuthenticationPrincipal Jwt jwt, @RequestParam long version,
            @Valid @RequestBody ReviewReplenishmentRequest input) {
        return ok(service.review(warehouseId, actor(jwt), id, version, input), "Replenishment request reviewed.");
    }
}
