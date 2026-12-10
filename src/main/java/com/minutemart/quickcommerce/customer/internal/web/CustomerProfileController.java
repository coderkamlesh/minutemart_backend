package com.minutemart.quickcommerce.customer.internal.web;

import com.minutemart.quickcommerce.customer.internal.dto.CustomerProfileResponse;
import com.minutemart.quickcommerce.customer.internal.dto.UpdateProfileRequest;
import com.minutemart.quickcommerce.customer.internal.service.CustomerProfileService;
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
@RequestMapping("/api/v1/customer/profile")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class CustomerProfileController {

    private final CustomerProfileService customerProfileService;

    @GetMapping
    ResponseEntity<ApiResponse<CustomerProfileResponse>> getProfile(@AuthenticationPrincipal Jwt jwt) {
        UUID accountId = AuthenticatedAccount.accountId(jwt);
        CustomerProfileResponse profile = customerProfileService.getProfile(accountId);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(profile, "Customer profile fetched successfully."));
    }

    @PutMapping
    ResponseEntity<ApiResponse<CustomerProfileResponse>> updateProfile(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateProfileRequest request) {
        UUID accountId = AuthenticatedAccount.accountId(jwt);
        CustomerProfileResponse updated = customerProfileService.updateProfile(accountId, request);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(updated, "Customer profile updated successfully."));
    }
}
