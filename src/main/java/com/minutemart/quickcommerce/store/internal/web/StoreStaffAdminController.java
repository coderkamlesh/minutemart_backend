package com.minutemart.quickcommerce.store.internal.web;

import com.minutemart.quickcommerce.store.internal.dto.AssignStaffRequest;
import com.minutemart.quickcommerce.store.internal.dto.ChangeDesignationRequest;
import com.minutemart.quickcommerce.store.internal.dto.StaffPage;
import com.minutemart.quickcommerce.store.internal.dto.StaffResponse;
import com.minutemart.quickcommerce.store.internal.enums.StaffDesignation;
import com.minutemart.quickcommerce.store.internal.enums.StaffStatus;
import com.minutemart.quickcommerce.store.internal.service.StoreStaffService;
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
@RequestMapping("/api/v1/admin/stores/{storeId}/staff")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class StoreStaffAdminController {
    private final StoreStaffService staff;

    @PostMapping
    ResponseEntity<ApiResponse<StaffResponse>> create(@PathVariable UUID storeId,
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody AssignStaffRequest request) {
        var result = staff.assign(storeId, request, AuthenticatedAccount.accountId(jwt));
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(result, "Staff assigned."));
    }

    @GetMapping
    ResponseEntity<ApiResponse<StaffPage>> list(@PathVariable UUID storeId,
            @RequestParam(required = false) StaffStatus status,
            @RequestParam(required = false) StaffDesignation designation,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ok(staff.list(storeId, status, designation, page, size), "Staff assignments retrieved.");
    }

    @GetMapping("/{id}")
    ResponseEntity<ApiResponse<StaffResponse>> get(@PathVariable UUID storeId, @PathVariable UUID id) {
        return ok(staff.get(storeId, id), "Staff retrieved.");
    }

    @PatchMapping("/{id}/designation")
    ResponseEntity<ApiResponse<StaffResponse>> changeDesignation(@PathVariable UUID storeId,
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version,
            @Valid @RequestBody ChangeDesignationRequest request) {
        var result = staff.changeDesignation(storeId, id, version, request.designation(),
                AuthenticatedAccount.accountId(jwt));
        return ok(result, "Designation changed.");
    }

    @PatchMapping("/{id}/activate")
    ResponseEntity<ApiResponse<StaffResponse>> activate(@PathVariable UUID storeId,
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version) {
        var result = staff.changeStatus(storeId, id, version, StaffStatus.ACTIVE,
                AuthenticatedAccount.accountId(jwt));
        return ok(result, "Staff activated.");
    }

    @PatchMapping("/{id}/deactivate")
    ResponseEntity<ApiResponse<StaffResponse>> deactivate(@PathVariable UUID storeId,
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version) {
        var result = staff.changeStatus(storeId, id, version, StaffStatus.INACTIVE,
                AuthenticatedAccount.accountId(jwt));
        return ok(result, "Staff deactivated.");
    }

    private static <T> ResponseEntity<ApiResponse<T>> ok(T data, String message) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate())
                .body(ApiResponse.success(data, message));
    }
}
