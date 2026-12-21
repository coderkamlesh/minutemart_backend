package com.minutemart.quickcommerce.delivery.internal.web;

import com.minutemart.quickcommerce.delivery.internal.dto.PickupAssignment;
import com.minutemart.quickcommerce.delivery.internal.dto.PickupProof;
import com.minutemart.quickcommerce.delivery.internal.dto.PickupRequest;
import com.minutemart.quickcommerce.delivery.internal.service.PartnerPickupService;
import com.minutemart.quickcommerce.delivery.internal.service.PickupConfirmationService;
import com.minutemart.quickcommerce.fulfillment.api.PackagePickupApi.Receipt;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.shared.security.AuthenticatedAccount;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class PickupController {
    private final PartnerPickupService pickups;
    private final PickupConfirmationService confirmations;

    @GetMapping("/delivery/me/assignments")
    ResponseEntity<ApiResponse<List<PickupAssignment>>> list(@AuthenticationPrincipal Jwt jwt) {
        return ok(pickups.list(AuthenticatedAccount.accountId(jwt), roles(jwt)), "Pickup assignments retrieved.");
    }

    @PostMapping("/delivery/me/assignments/{assignmentId}/pickup-proof")
    ResponseEntity<ApiResponse<PickupProof>> issue(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID assignmentId) {
        return ok(pickups.issue(AuthenticatedAccount.accountId(jwt), roles(jwt), assignmentId), "Pickup proof issued.");
    }

    @PostMapping("/stores/{storeId}/packages/{packageId}/pickup")
    ResponseEntity<ApiResponse<Receipt>> confirm(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID storeId, @PathVariable UUID packageId, @Valid @RequestBody PickupRequest request) {
        return ok(confirmations.confirm(storeId, packageId, AuthenticatedAccount.accountId(jwt), roles(jwt), request),
                "Pickup confirmed.");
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
