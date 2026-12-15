package com.minutemart.quickcommerce.serviceability.internal.web;

import com.minutemart.quickcommerce.serviceability.internal.dto.CoveragePage;
import com.minutemart.quickcommerce.serviceability.internal.dto.CoverageResponse;
import com.minutemart.quickcommerce.serviceability.internal.dto.CreateCoverageRequest;
import com.minutemart.quickcommerce.serviceability.internal.dto.UpdateCoverageRequest;
import com.minutemart.quickcommerce.serviceability.internal.enums.CoverageStatus;
import com.minutemart.quickcommerce.serviceability.internal.service.CoverageService;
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
@RequestMapping("/api/v1/admin/serviceability/coverage")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class CoverageAdminController {
    private final CoverageService coverageService;

    @PostMapping
    ResponseEntity<ApiResponse<CoverageResponse>> create(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateCoverageRequest request) {
        var result = coverageService.create(request, AuthenticatedAccount.accountId(jwt));
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(result, "Coverage mapping created."));
    }

    @GetMapping
    ResponseEntity<ApiResponse<CoveragePage>> list(@RequestParam(required = false) String countryCode,
            @RequestParam(required = false) String postalCode, @RequestParam(required = false) UUID storeId,
            @RequestParam(required = false) CoverageStatus status, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return ok(coverageService.list(countryCode, postalCode, storeId, status, page, size),
                "Coverage mappings retrieved.");
    }

    @GetMapping("/{id}")
    ResponseEntity<ApiResponse<CoverageResponse>> get(@PathVariable UUID id) {
        return ok(coverageService.get(id), "Coverage mapping retrieved.");
    }

    @PutMapping("/{id}")
    ResponseEntity<ApiResponse<CoverageResponse>> updatePriority(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version, @Valid @RequestBody UpdateCoverageRequest request) {
        var result = coverageService.updatePriority(id, version, request, AuthenticatedAccount.accountId(jwt));
        return ok(result, "Coverage priority updated.");
    }

    @PatchMapping("/{id}/activate")
    ResponseEntity<ApiResponse<CoverageResponse>> activate(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @RequestParam long version) {
        var result = coverageService.activate(id, version, AuthenticatedAccount.accountId(jwt));
        return ok(result, "Coverage mapping activated.");
    }

    @PatchMapping("/{id}/deactivate")
    ResponseEntity<ApiResponse<CoverageResponse>> deactivate(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
            @RequestParam long version) {
        var result = coverageService.deactivate(id, version, AuthenticatedAccount.accountId(jwt));
        return ok(result, "Coverage mapping deactivated.");
    }

    private static <T> ResponseEntity<ApiResponse<T>> ok(T data, String message) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate())
                .body(ApiResponse.success(data, message));
    }
}
