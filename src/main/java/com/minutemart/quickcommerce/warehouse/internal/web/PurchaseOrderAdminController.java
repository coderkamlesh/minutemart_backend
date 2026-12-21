package com.minutemart.quickcommerce.warehouse.internal.web;

import com.minutemart.quickcommerce.warehouse.internal.dto.CreatePurchaseOrderRequest;
import com.minutemart.quickcommerce.warehouse.internal.dto.PurchaseOrderChange;
import com.minutemart.quickcommerce.warehouse.internal.dto.PurchaseOrderDetails;
import com.minutemart.quickcommerce.warehouse.internal.dto.PurchaseOrderPage;
import com.minutemart.quickcommerce.warehouse.internal.dto.PurchaseOrderReason;
import com.minutemart.quickcommerce.warehouse.internal.dto.PurchaseOrderSummary;
import com.minutemart.quickcommerce.warehouse.internal.enums.PurchaseOrderStatus;
import com.minutemart.quickcommerce.warehouse.internal.service.PurchaseOrderQuery;
import com.minutemart.quickcommerce.warehouse.internal.service.PurchaseOrderService;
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
@RequestMapping("/api/v1/admin/warehouses/{warehouseId}/purchase-orders")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PurchaseOrderAdminController {
    private final PurchaseOrderService orders;
    private final PurchaseOrderQuery query;

    @PostMapping
    ResponseEntity<ApiResponse<PurchaseOrderDetails>> issue(@PathVariable UUID warehouseId,
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreatePurchaseOrderRequest request) {
        var result = orders.issue(warehouseId, request, AuthenticatedAccount.accountId(jwt));
        if (!result.created()) {
            return ok(result.details(), "Purchase order retrieved.");
        }
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(result.details(), "Purchase order issued."));
    }

    @GetMapping
    ResponseEntity<ApiResponse<PurchaseOrderPage>> list(@PathVariable UUID warehouseId,
            @RequestParam(required = false) PurchaseOrderStatus status,
            @RequestParam(required = false) UUID sellerId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ok(query.list(warehouseId, status, sellerId, page, size), "Purchase orders retrieved.");
    }

    @GetMapping("/{id}")
    ResponseEntity<ApiResponse<PurchaseOrderDetails>> details(@PathVariable UUID warehouseId, @PathVariable UUID id) {
        return ok(query.details(warehouseId, id), "Purchase order retrieved.");
    }

    @GetMapping("/{id}/history")
    ResponseEntity<ApiResponse<List<PurchaseOrderChange>>> history(@PathVariable UUID warehouseId,
            @PathVariable UUID id) {
        return ok(query.history(warehouseId, id), "Purchase order history retrieved.");
    }

    @PatchMapping("/{id}/hold")
    ResponseEntity<ApiResponse<PurchaseOrderSummary>> hold(@PathVariable UUID warehouseId,
            @PathVariable UUID id, @RequestParam long version, @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody PurchaseOrderReason request) {
        var result = orders.changeStatus(warehouseId, id, version, PurchaseOrderStatus.ON_HOLD,
                request.reason().strip(), AuthenticatedAccount.accountId(jwt));
        return ok(result, "Purchase order placed on hold.");
    }

    @PatchMapping("/{id}/resume")
    ResponseEntity<ApiResponse<PurchaseOrderSummary>> resume(@PathVariable UUID warehouseId,
            @PathVariable UUID id, @RequestParam long version, @AuthenticationPrincipal Jwt jwt) {
        var result = orders.changeStatus(warehouseId, id, version, PurchaseOrderStatus.ISSUED,
                null, AuthenticatedAccount.accountId(jwt));
        return ok(result, "Purchase order resumed.");
    }

    @PatchMapping("/{id}/cancel")
    ResponseEntity<ApiResponse<PurchaseOrderSummary>> cancel(@PathVariable UUID warehouseId,
            @PathVariable UUID id, @RequestParam long version, @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody PurchaseOrderReason request) {
        var result = orders.changeStatus(warehouseId, id, version, PurchaseOrderStatus.CANCELLED,
                request.reason().strip(), AuthenticatedAccount.accountId(jwt));
        return ok(result, "Purchase order cancelled.");
    }

    private static <T> ResponseEntity<ApiResponse<T>> ok(T data, String message) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate())
                .body(ApiResponse.success(data, message));
    }
}
