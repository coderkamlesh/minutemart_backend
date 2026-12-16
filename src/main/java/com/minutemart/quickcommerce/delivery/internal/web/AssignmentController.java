package com.minutemart.quickcommerce.delivery.internal.web;

import com.minutemart.quickcommerce.delivery.internal.dto.AssignmentReceipt;
import com.minutemart.quickcommerce.delivery.internal.dto.AssignmentRequest;
import com.minutemart.quickcommerce.delivery.internal.service.AssignmentService;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/stores/{storeId}/packages/{packageId}/assignment")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class AssignmentController {
    private final AssignmentService assignments;

    @PutMapping
    ResponseEntity<ApiResponse<AssignmentReceipt>> assign(@PathVariable UUID storeId, @PathVariable UUID packageId,
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AssignmentRequest request) {
        var receipt = assignments.assign(storeId, packageId, AuthenticatedAccount.accountId(jwt), roles(jwt), request);
        return ok(receipt, "Assignment receipt retrieved.");
    }

    @GetMapping
    ResponseEntity<ApiResponse<AssignmentReceipt>> current(@PathVariable UUID storeId, @PathVariable UUID packageId,
            @AuthenticationPrincipal Jwt jwt) {
        AuthenticatedAccount.accountId(jwt);
        return ok(assignments.current(storeId, packageId, roles(jwt)), "Current assignment retrieved.");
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
