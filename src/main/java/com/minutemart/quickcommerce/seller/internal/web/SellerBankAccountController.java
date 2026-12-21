package com.minutemart.quickcommerce.seller.internal.web;

import com.minutemart.quickcommerce.seller.internal.dto.BankAccountDetails;
import com.minutemart.quickcommerce.seller.internal.dto.SellerBankAccountResponse;
import com.minutemart.quickcommerce.seller.internal.dto.UpdateBankAccountRequest;
import com.minutemart.quickcommerce.seller.internal.service.SellerBankAccountService;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/seller/bank-account")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SellerBankAccountController {
    private final SellerBankAccountService accounts;

    @PostMapping
    ResponseEntity<ApiResponse<SellerBankAccountResponse>> create(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody BankAccountDetails details) {
        var result = accounts.create(AuthenticatedAccount.accountId(jwt), details);
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore().cachePrivate())
                .body(ApiResponse.success(result, "Bank account added."));
    }

    @GetMapping
    ResponseEntity<ApiResponse<SellerBankAccountResponse>> get(@AuthenticationPrincipal Jwt jwt) {
        var result = accounts.current(AuthenticatedAccount.accountId(jwt));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate())
                .body(ApiResponse.success(result, "Bank account retrieved."));
    }

    @PutMapping
    ResponseEntity<ApiResponse<SellerBankAccountResponse>> update(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody UpdateBankAccountRequest request) {
        var result = accounts.update(AuthenticatedAccount.accountId(jwt), request);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate())
                .body(ApiResponse.success(result, "Bank account updated. Verification required."));
    }

    @DeleteMapping
    ResponseEntity<ApiResponse<Void>> delete(@AuthenticationPrincipal Jwt jwt,
            @RequestParam UUID bankAccountId, @RequestParam long version) {
        accounts.delete(AuthenticatedAccount.accountId(jwt), bankAccountId, version);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate())
                .body(ApiResponse.success("Bank account removed."));
    }
}
