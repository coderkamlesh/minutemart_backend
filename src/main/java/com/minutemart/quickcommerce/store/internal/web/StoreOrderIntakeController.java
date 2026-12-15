package com.minutemart.quickcommerce.store.internal.web;

import static com.minutemart.quickcommerce.store.internal.web.StoreManagementWeb.actor;
import static com.minutemart.quickcommerce.store.internal.web.StoreManagementWeb.ok;

import com.minutemart.quickcommerce.store.internal.dto.OrderControlReason;
import com.minutemart.quickcommerce.store.internal.dto.OrderIntake;
import com.minutemart.quickcommerce.store.internal.service.StoreOperationsService;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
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
@RequestMapping("/api/v1/stores/{storeId}/order-intake")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class StoreOrderIntakeController {
    private final StoreOperationsService operations;

    @GetMapping
    ResponseEntity<ApiResponse<OrderIntake>> get(@PathVariable UUID storeId, @AuthenticationPrincipal Jwt jwt) {
        return ok(operations.get(storeId, actor(jwt)), "Order intake retrieved.");
    }

    @PatchMapping("/pause")
    ResponseEntity<ApiResponse<OrderIntake>> pause(@PathVariable UUID storeId, @RequestParam long version,
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody OrderControlReason request) {
        return ok(operations.change(storeId, actor(jwt), version, false, request.reason()), "Order intake paused.");
    }

    @PatchMapping("/resume")
    ResponseEntity<ApiResponse<OrderIntake>> resume(@PathVariable UUID storeId, @RequestParam long version,
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody OrderControlReason request) {
        return ok(operations.change(storeId, actor(jwt), version, true, request.reason()), "Order intake enabled.");
    }
}
