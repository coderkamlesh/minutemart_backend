package com.minutemart.quickcommerce.warehouse.internal.web;

import com.minutemart.quickcommerce.warehouse.internal.dto.CreateZoneRequest;
import com.minutemart.quickcommerce.warehouse.internal.dto.ZoneDetails;
import com.minutemart.quickcommerce.warehouse.internal.dto.ZonePage;
import com.minutemart.quickcommerce.warehouse.internal.dto.ZoneResponse;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseStatus;
import com.minutemart.quickcommerce.warehouse.internal.service.WarehouseZoneService;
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
@RequestMapping("/api/v1/admin/warehouses/{warehouseId}/zones")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class WarehouseZoneAdminController {
    private final WarehouseZoneService zones;

    @PostMapping
    ResponseEntity<ApiResponse<ZoneResponse>> create(@PathVariable UUID warehouseId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateZoneRequest request) {
        var result = zones.create(warehouseId, request, AuthenticatedAccount.accountId(jwt));
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(result, "Zone created."));
    }

    @GetMapping
    ResponseEntity<ApiResponse<ZonePage>> list(@PathVariable UUID warehouseId,
            @RequestParam(required = false) WarehouseStatus status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ok(zones.list(warehouseId, status, page, size), "Zones retrieved.");
    }

    @GetMapping("/{id}")
    ResponseEntity<ApiResponse<ZoneResponse>> get(@PathVariable UUID warehouseId, @PathVariable UUID id) {
        return ok(zones.get(warehouseId, id), "Zone retrieved.");
    }

    @PutMapping("/{id}")
    ResponseEntity<ApiResponse<ZoneResponse>> update(@PathVariable UUID warehouseId,
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version,
            @Valid @RequestBody ZoneDetails details) {
        var result = zones.update(warehouseId, id, version, details, AuthenticatedAccount.accountId(jwt));
        return ok(result, "Zone updated.");
    }

    @PatchMapping("/{id}/activate")
    ResponseEntity<ApiResponse<ZoneResponse>> activate(@PathVariable UUID warehouseId,
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version) {
        var result = zones.changeStatus(warehouseId, id, version, WarehouseStatus.ACTIVE,
                AuthenticatedAccount.accountId(jwt));
        return ok(result, "Zone activated.");
    }

    @PatchMapping("/{id}/deactivate")
    ResponseEntity<ApiResponse<ZoneResponse>> deactivate(@PathVariable UUID warehouseId,
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version) {
        var result = zones.changeStatus(warehouseId, id, version, WarehouseStatus.INACTIVE,
                AuthenticatedAccount.accountId(jwt));
        return ok(result, "Zone deactivated.");
    }

    private static <T> ResponseEntity<ApiResponse<T>> ok(T data, String message) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate())
                .body(ApiResponse.success(data, message));
    }
}
