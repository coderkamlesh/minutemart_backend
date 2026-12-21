package com.minutemart.quickcommerce.warehouse.internal.web;

import com.minutemart.quickcommerce.warehouse.internal.dto.CreateWarehouseRequest;
import com.minutemart.quickcommerce.warehouse.internal.dto.WarehouseDetails;
import com.minutemart.quickcommerce.warehouse.internal.dto.WarehousePage;
import com.minutemart.quickcommerce.warehouse.internal.dto.WarehouseResponse;
import com.minutemart.quickcommerce.warehouse.internal.enums.WarehouseStatus;
import com.minutemart.quickcommerce.warehouse.internal.service.WarehouseService;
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
@RequestMapping("/api/v1/admin/warehouses")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class WarehouseAdminController {
    private final WarehouseService warehouses;

    @PostMapping
    ResponseEntity<ApiResponse<WarehouseResponse>> create(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateWarehouseRequest request) {
        var result = warehouses.create(request, AuthenticatedAccount.accountId(jwt));
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(result, "Warehouse created."));
    }

    @GetMapping
    ResponseEntity<ApiResponse<WarehousePage>> list(@RequestParam(required = false) WarehouseStatus status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ok(warehouses.list(status, page, size), "Warehouses retrieved.");
    }

    @GetMapping("/{id}")
    ResponseEntity<ApiResponse<WarehouseResponse>> get(@PathVariable UUID id) {
        return ok(warehouses.get(id), "Warehouse retrieved.");
    }

    @PutMapping("/{id}")
    ResponseEntity<ApiResponse<WarehouseResponse>> update(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version, @Valid @RequestBody WarehouseDetails details) {
        var result = warehouses.update(id, version, details, AuthenticatedAccount.accountId(jwt));
        return ok(result, "Warehouse updated.");
    }

    @PatchMapping("/{id}/activate")
    ResponseEntity<ApiResponse<WarehouseResponse>> activate(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version) {
        var result = warehouses.changeStatus(id, version, WarehouseStatus.ACTIVE,
                AuthenticatedAccount.accountId(jwt));
        return ok(result, "Warehouse activated.");
    }

    @PatchMapping("/{id}/deactivate")
    ResponseEntity<ApiResponse<WarehouseResponse>> deactivate(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version) {
        var result = warehouses.changeStatus(id, version, WarehouseStatus.INACTIVE,
                AuthenticatedAccount.accountId(jwt));
        return ok(result, "Warehouse deactivated.");
    }

    private static <T> ResponseEntity<ApiResponse<T>> ok(T data, String message) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate())
                .body(ApiResponse.success(data, message));
    }
}
