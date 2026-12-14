package com.minutemart.quickcommerce.seller.internal.web;

import com.minutemart.quickcommerce.seller.internal.dto.SellerBusinessDetails;
import com.minutemart.quickcommerce.seller.internal.dto.SellerRegistrationResponse;
import com.minutemart.quickcommerce.seller.internal.dto.UpdateSellerDraftRequest;
import com.minutemart.quickcommerce.seller.internal.service.SellerRegistrationService;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.shared.security.AuthenticatedAccount;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/seller/registration")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SellerRegistrationController {
    private final SellerRegistrationService registrations;

    @PostMapping
    ResponseEntity<ApiResponse<SellerRegistrationResponse>> register(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SellerBusinessDetails business) {
        return response(registrations.register(AuthenticatedAccount.accountId(jwt), business));
    }

    @GetMapping
    ResponseEntity<ApiResponse<SellerRegistrationResponse>> current(@AuthenticationPrincipal Jwt jwt) {
        return response(registrations.current(AuthenticatedAccount.accountId(jwt)));
    }

    @PutMapping
    ResponseEntity<ApiResponse<SellerRegistrationResponse>> update(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UpdateSellerDraftRequest request) {
        return response(registrations.update(AuthenticatedAccount.accountId(jwt), request));
    }

    private ResponseEntity<ApiResponse<SellerRegistrationResponse>> response(SellerRegistrationResponse registration) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(registration, "Seller registration retrieved successfully."));
    }
}
