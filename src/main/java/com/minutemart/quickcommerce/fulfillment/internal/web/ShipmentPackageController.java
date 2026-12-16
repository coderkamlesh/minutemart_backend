package com.minutemart.quickcommerce.fulfillment.internal.web;

import com.minutemart.quickcommerce.fulfillment.internal.dto.PackRequest;
import com.minutemart.quickcommerce.fulfillment.internal.dto.PackageDetails;
import com.minutemart.quickcommerce.fulfillment.internal.dto.PackageReceipt;
import com.minutemart.quickcommerce.fulfillment.internal.service.PackingService;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/stores/{storeId}")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ShipmentPackageController {
    private final PackingService packing;

    @PostMapping("/pick-tasks/{taskId}/pack")
    ResponseEntity<ApiResponse<PackageReceipt>> pack(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID storeId,
            @PathVariable UUID taskId, @Valid @RequestBody PackRequest request) {
        var receipt = packing.pack(storeId, taskId, AuthenticatedAccount.accountId(jwt), roles(jwt), request);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(receipt, "Package sealed."));
    }

    @GetMapping("/packages/{packageId}")
    ResponseEntity<ApiResponse<PackageDetails>> details(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID storeId, @PathVariable UUID packageId) {
        var details = packing.details(storeId, packageId, AuthenticatedAccount.accountId(jwt), roles(jwt));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(details, "Package details fetched."));
    }

    private Set<String> roles(Jwt jwt) {
        var roles = jwt.getClaimAsStringList("roles");
        return roles == null ? Set.of() : Set.copyOf(roles);
    }
}
