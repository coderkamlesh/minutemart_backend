package com.minutemart.quickcommerce.warehouse.internal.web;

import com.minutemart.quickcommerce.warehouse.internal.dto.CreateBinRequest;
import com.minutemart.quickcommerce.warehouse.internal.dto.BinDetails;
import com.minutemart.quickcommerce.warehouse.internal.dto.BinPage;
import com.minutemart.quickcommerce.warehouse.internal.dto.BinResponse;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseStatus;
import com.minutemart.quickcommerce.warehouse.internal.service.WarehouseBinService;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/warehouses/{warehouseId}/zones/{zoneId}/bins")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class WarehouseBinAdminController {
    private final WarehouseBinService bins;

    @PostMapping
    ResponseEntity<ApiResponse<BinResponse>> create(@PathVariable UUID warehouseId, @PathVariable UUID zoneId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateBinRequest request) {
        var result = bins.create(warehouseId, zoneId, request, AuthenticatedAccount.accountId(jwt));
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(result, "Bin created."));
    }

    @GetMapping
    ResponseEntity<ApiResponse<BinPage>> list(@PathVariable UUID warehouseId, @PathVariable UUID zoneId,
            @RequestParam(required = false) WarehouseStatus status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ok(bins.list(warehouseId, zoneId, status, page, size), "Bins retrieved.");
    }

    @GetMapping("/{id}")
    ResponseEntity<ApiResponse<BinResponse>> get(@PathVariable UUID warehouseId, @PathVariable UUID zoneId, @PathVariable UUID id) {
        return ok(bins.get(warehouseId, zoneId, id), "Bin retrieved.");
    }

    @PutMapping("/{id}")
    ResponseEntity<ApiResponse<BinResponse>> update(@PathVariable UUID warehouseId, @PathVariable UUID zoneId,
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version,
            @Valid @RequestBody BinDetails details) {
        var result = bins.update(warehouseId, zoneId, id, version, details, AuthenticatedAccount.accountId(jwt));
        return ok(result, "Bin updated.");
    }

    @PatchMapping("/{id}/activate")
    ResponseEntity<ApiResponse<BinResponse>> activate(@PathVariable UUID warehouseId, @PathVariable UUID zoneId,
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version) {
        var result = bins.changeStatus(warehouseId, zoneId, id, version, WarehouseStatus.ACTIVE,
                AuthenticatedAccount.accountId(jwt));
        return ok(result, "Bin activated.");
    }

    @PatchMapping("/{id}/deactivate")
    ResponseEntity<ApiResponse<BinResponse>> deactivate(@PathVariable UUID warehouseId, @PathVariable UUID zoneId,
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version) {
        var result = bins.changeStatus(warehouseId, zoneId, id, version, WarehouseStatus.INACTIVE,
                AuthenticatedAccount.accountId(jwt));
        return ok(result, "Bin deactivated.");
    }

    private static <T> ResponseEntity<ApiResponse<T>> ok(T data, String message) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate())
                .body(ApiResponse.success(data, message));
    }
}
