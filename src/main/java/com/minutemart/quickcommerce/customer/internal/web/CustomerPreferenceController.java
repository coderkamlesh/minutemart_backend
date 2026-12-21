package com.minutemart.quickcommerce.customer.internal.web;

import com.minutemart.quickcommerce.customer.internal.dto.CustomerPreferenceResponse;
import com.minutemart.quickcommerce.customer.internal.dto.UpdatePreferenceRequest;
import com.minutemart.quickcommerce.customer.internal.service.CustomerPreferenceService;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.shared.security.AuthenticatedAccount;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/customer/preferences")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class CustomerPreferenceController {

    private final CustomerPreferenceService customerPreferenceService;

    @GetMapping
    ResponseEntity<ApiResponse<CustomerPreferenceResponse>> getPreferences(@AuthenticationPrincipal Jwt jwt) {
        UUID accountId = AuthenticatedAccount.accountId(jwt);
        CustomerPreferenceResponse preferences = customerPreferenceService.getPreferences(accountId);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(preferences, "Customer preferences fetched successfully."));
    }

    @PutMapping
    ResponseEntity<ApiResponse<CustomerPreferenceResponse>> updatePreferences(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdatePreferenceRequest request) {
        UUID accountId = AuthenticatedAccount.accountId(jwt);
        CustomerPreferenceResponse updated = customerPreferenceService.updatePreferences(accountId, request);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(updated, "Customer preferences updated successfully."));
    }
}
