package com.minutemart.quickcommerce.seller.internal.web;

import com.minutemart.quickcommerce.seller.internal.dto.SellerAddressBook;
import com.minutemart.quickcommerce.seller.internal.dto.SellerAddressDetails;
import com.minutemart.quickcommerce.seller.internal.dto.SellerAddressResponse;
import com.minutemart.quickcommerce.seller.internal.dto.UpdateSellerAddressRequest;
import com.minutemart.quickcommerce.seller.internal.service.SellerAddressService;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/seller/addresses")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SellerAddressController {
    private final SellerAddressService addresses;

    @PostMapping
    ResponseEntity<ApiResponse<SellerAddressResponse>> create(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SellerAddressDetails request) {
        var address = addresses.create(AuthenticatedAccount.accountId(jwt), request);
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(address, "Seller address created."));
    }

    @GetMapping
    ResponseEntity<ApiResponse<SellerAddressBook>> list(@AuthenticationPrincipal Jwt jwt) {
        return ok(addresses.list(AuthenticatedAccount.accountId(jwt)), "Seller addresses retrieved.");
    }

    @GetMapping("/{addressId}")
    ResponseEntity<ApiResponse<SellerAddressResponse>> get(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID addressId) {
        return ok(addresses.get(AuthenticatedAccount.accountId(jwt), addressId), "Seller address retrieved.");
    }

    @PutMapping("/{addressId}")
    ResponseEntity<ApiResponse<SellerAddressResponse>> update(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID addressId,
            @Valid @RequestBody UpdateSellerAddressRequest request) {
        return ok(addresses.update(AuthenticatedAccount.accountId(jwt), addressId, request), "Seller address updated.");
    }

    @PatchMapping("/{addressId}/default")
    ResponseEntity<ApiResponse<SellerAddressResponse>> setDefault(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID addressId) {
        return ok(addresses.setDefault(AuthenticatedAccount.accountId(jwt), addressId), "Default address updated.");
    }

    @DeleteMapping("/{addressId}")
    ResponseEntity<ApiResponse<Void>> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID addressId) {
        addresses.delete(AuthenticatedAccount.accountId(jwt), addressId);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Seller address deleted."));
    }

    private static <T> ResponseEntity<ApiResponse<T>> ok(T data, String message) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success(data, message));
    }
}
