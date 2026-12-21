package com.minutemart.quickcommerce.store.internal.web;

import com.minutemart.quickcommerce.store.internal.dto.CreateDarkStoreRequest;
import com.minutemart.quickcommerce.store.internal.dto.DarkStoreDetails;
import com.minutemart.quickcommerce.store.internal.dto.DarkStorePage;
import com.minutemart.quickcommerce.store.internal.dto.DarkStoreResponse;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreStatus;
import com.minutemart.quickcommerce.store.internal.service.DarkStoreService;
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
@RequestMapping("/api/v1/admin/stores")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class DarkStoreAdminController {
    private final DarkStoreService stores;

    @PostMapping
    ResponseEntity<ApiResponse<DarkStoreResponse>> create(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateDarkStoreRequest request) {
        var result = stores.create(request, AuthenticatedAccount.accountId(jwt));
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(result, "Dark store created."));
    }

    @GetMapping
    ResponseEntity<ApiResponse<DarkStorePage>> list(@RequestParam(required = false) DarkStoreStatus status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return ok(stores.list(status, page, size), "Dark stores retrieved.");
    }

    @GetMapping("/{id}")
    ResponseEntity<ApiResponse<DarkStoreResponse>> get(@PathVariable UUID id) {
        return ok(stores.get(id), "Dark store retrieved.");
    }

    @PutMapping("/{id}")
    ResponseEntity<ApiResponse<DarkStoreResponse>> update(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version, @Valid @RequestBody DarkStoreDetails details) {
        var result = stores.update(id, version, details, AuthenticatedAccount.accountId(jwt));
        return ok(result, "Dark store updated.");
    }

    @PatchMapping("/{id}/activate")
    ResponseEntity<ApiResponse<DarkStoreResponse>> activate(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version) {
        var result = stores.changeStatus(id, version, DarkStoreStatus.ACTIVE,
                AuthenticatedAccount.accountId(jwt));
        return ok(result, "Dark store activated.");
    }

    @PatchMapping("/{id}/deactivate")
    ResponseEntity<ApiResponse<DarkStoreResponse>> deactivate(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version) {
        var result = stores.changeStatus(id, version, DarkStoreStatus.INACTIVE,
                AuthenticatedAccount.accountId(jwt));
        return ok(result, "Dark store deactivated.");
    }

    private static <T> ResponseEntity<ApiResponse<T>> ok(T data, String message) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate())
                .body(ApiResponse.success(data, message));
    }
}
