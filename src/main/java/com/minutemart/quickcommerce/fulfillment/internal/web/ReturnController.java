package com.minutemart.quickcommerce.fulfillment.internal.web;

import com.minutemart.quickcommerce.fulfillment.internal.dto.ReturnInspectionReceipt;
import com.minutemart.quickcommerce.fulfillment.internal.dto.ReturnInspectionRequest;
import com.minutemart.quickcommerce.fulfillment.internal.service.ReturnInspectionService;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/stores/{storeId}")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ReturnController {
    private final ReturnInspectionService inspections;

    @PostMapping("/packages/{packageId}/return-inspection")
    ResponseEntity<ApiResponse<ReturnInspectionReceipt>> inspect(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID storeId, @PathVariable UUID packageId,
            @Valid @RequestBody ReturnInspectionRequest request) {
        var receipt = inspections.inspect(storeId, packageId, AuthenticatedAccount.accountId(jwt),
                roles(jwt), request);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(receipt, "Return inspected."));
    }

    private Set<String> roles(Jwt jwt) {
        var roles = jwt.getClaimAsStringList("roles");
        return roles == null ? Set.of() : Set.copyOf(roles);
    }
}
