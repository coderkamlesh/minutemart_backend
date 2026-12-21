package com.minutemart.quickcommerce.seller.internal.web;

import com.minutemart.quickcommerce.seller.internal.dto.RejectBankAccountRequest;
import com.minutemart.quickcommerce.seller.internal.dto.SellerBankAccountResponse;
import com.minutemart.quickcommerce.seller.internal.dto.VerifyBankAccountRequest;
import com.minutemart.quickcommerce.seller.internal.service.SellerBankAccountService;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/sellers/{sellerId}/bank-account")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SellerBankAccountAdminController {
    private final SellerBankAccountService accounts;

    @GetMapping
    ResponseEntity<ApiResponse<SellerBankAccountResponse>> get(@PathVariable UUID sellerId) {
        return ok(accounts.forSeller(sellerId), "Bank account retrieved.");
    }

    @PatchMapping("/verify")
    ResponseEntity<ApiResponse<SellerBankAccountResponse>> verify(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID sellerId, @Valid @RequestBody VerifyBankAccountRequest request) {
        return ok(accounts.verify(sellerId, AuthenticatedAccount.accountId(jwt), request), "Bank account verified.");
    }

    @PatchMapping("/reject")
    ResponseEntity<ApiResponse<SellerBankAccountResponse>> reject(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID sellerId, @Valid @RequestBody RejectBankAccountRequest request) {
        return ok(accounts.reject(sellerId, AuthenticatedAccount.accountId(jwt), request), "Bank account rejected.");
    }

    private static ResponseEntity<ApiResponse<SellerBankAccountResponse>> ok(
            SellerBankAccountResponse result, String message) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate())
                .body(ApiResponse.success(result, message));
    }
}
