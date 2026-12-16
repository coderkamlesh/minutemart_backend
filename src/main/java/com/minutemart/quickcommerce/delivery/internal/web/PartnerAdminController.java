package com.minutemart.quickcommerce.delivery.internal.web;

import com.minutemart.quickcommerce.delivery.internal.dto.PartnerPage;
import com.minutemart.quickcommerce.delivery.internal.dto.PartnerResponse;
import com.minutemart.quickcommerce.delivery.internal.dto.PartnerStatusRequest;
import com.minutemart.quickcommerce.delivery.internal.service.PartnerAdminService;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.shared.security.AuthenticatedAccount;
import jakarta.validation.Valid;
import java.util.Set;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/stores/{storeId}/delivery-partners")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PartnerAdminController {
    private final PartnerAdminService partners;

    @PutMapping("/{accountId}")
    ResponseEntity<ApiResponse<PartnerResponse>> approve(@PathVariable UUID storeId, @PathVariable UUID accountId,
            @AuthenticationPrincipal Jwt jwt) {
        var result = partners.approve(storeId, accountId, AuthenticatedAccount.accountId(jwt), roles(jwt));
        return ok(result, "Delivery partner registration retrieved.");
    }

    @PatchMapping("/{accountId}/status")
    ResponseEntity<ApiResponse<PartnerResponse>> changeStatus(@PathVariable UUID storeId, @PathVariable UUID accountId,
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PartnerStatusRequest request) {
        var result = partners.changeStatus(storeId, accountId, AuthenticatedAccount.accountId(jwt), roles(jwt), request);
        return ok(result, "Delivery partner status saved.");
    }

    @GetMapping
    ResponseEntity<ApiResponse<PartnerPage>> list(@PathVariable UUID storeId, @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        AuthenticatedAccount.accountId(jwt);
        return ok(partners.list(storeId, roles(jwt), page, size), "Delivery partners retrieved.");
    }

    private Set<String> roles(Jwt jwt) {
        var roles = jwt.getClaimAsStringList("roles");
        return roles == null ? Set.of() : Set.copyOf(roles);
    }

    private static <T> ResponseEntity<ApiResponse<T>> ok(T data, String message) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate())
                .body(ApiResponse.success(data, message));
    }
}
