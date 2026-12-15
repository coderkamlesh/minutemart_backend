package com.minutemart.quickcommerce.warehouse.internal.web;

import com.minutemart.quickcommerce.warehouse.internal.dto.AssignStaffRequest;
import com.minutemart.quickcommerce.warehouse.internal.dto.ChangeDesignationRequest;
import com.minutemart.quickcommerce.warehouse.internal.dto.StaffPage;
import com.minutemart.quickcommerce.warehouse.internal.dto.StaffResponse;
import com.minutemart.quickcommerce.warehouse.internal.enums.StaffDesignation;
import com.minutemart.quickcommerce.warehouse.internal.enums.StaffStatus;
import com.minutemart.quickcommerce.warehouse.internal.service.WarehouseStaffService;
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
@RequestMapping("/api/v1/admin/warehouses/{warehouseId}/staff")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class WarehouseStaffAdminController {
    private final WarehouseStaffService staff;

    @PostMapping
    ResponseEntity<ApiResponse<StaffResponse>> create(@PathVariable UUID warehouseId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody AssignStaffRequest request) {
        var result = staff.assign(warehouseId, request, AuthenticatedAccount.accountId(jwt));
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(result, "Staff assigned."));
    }

    @GetMapping
    ResponseEntity<ApiResponse<StaffPage>> list(@PathVariable UUID warehouseId,
            @RequestParam(required = false) StaffStatus status,
            @RequestParam(required = false) StaffDesignation designation,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ok(staff.list(warehouseId, status, designation, page, size), "Staff assignments retrieved.");
    }

    @GetMapping("/{id}")
    ResponseEntity<ApiResponse<StaffResponse>> get(@PathVariable UUID warehouseId, @PathVariable UUID id) {
        return ok(staff.get(warehouseId, id), "Staff retrieved.");
    }

    @PatchMapping("/{id}/designation")
    ResponseEntity<ApiResponse<StaffResponse>> changeDesignation(@PathVariable UUID warehouseId,
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version,
            @Valid @RequestBody ChangeDesignationRequest request) {
        var result = staff.changeDesignation(warehouseId, id, version, request.designation(),
                AuthenticatedAccount.accountId(jwt));
        return ok(result, "Designation changed.");
    }

    @PatchMapping("/{id}/activate")
    ResponseEntity<ApiResponse<StaffResponse>> activate(@PathVariable UUID warehouseId,
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version) {
        var result = staff.changeStatus(warehouseId, id, version, StaffStatus.ACTIVE,
                AuthenticatedAccount.accountId(jwt));
        return ok(result, "Staff activated.");
    }

    @PatchMapping("/{id}/deactivate")
    ResponseEntity<ApiResponse<StaffResponse>> deactivate(@PathVariable UUID warehouseId,
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version) {
        var result = staff.changeStatus(warehouseId, id, version, StaffStatus.INACTIVE,
                AuthenticatedAccount.accountId(jwt));
        return ok(result, "Staff deactivated.");
    }

    private static <T> ResponseEntity<ApiResponse<T>> ok(T data, String message) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate())
                .body(ApiResponse.success(data, message));
    }
}
