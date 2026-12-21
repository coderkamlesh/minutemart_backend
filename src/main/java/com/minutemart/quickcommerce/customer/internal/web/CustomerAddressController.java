package com.minutemart.quickcommerce.customer.internal.web;

import com.minutemart.quickcommerce.customer.internal.dto.CreateAddressRequest;
import com.minutemart.quickcommerce.customer.internal.dto.CustomerAddressResponse;
import com.minutemart.quickcommerce.customer.internal.dto.UpdateAddressRequest;
import com.minutemart.quickcommerce.customer.internal.service.CustomerAddressService;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.shared.security.AuthenticatedAccount;
import jakarta.validation.Valid;
import java.util.List;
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
@RequestMapping("/api/v1/customer/addresses")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class CustomerAddressController {

    private final CustomerAddressService customerAddressService;

    @PostMapping
    ResponseEntity<ApiResponse<CustomerAddressResponse>> createAddress(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateAddressRequest request) {
        UUID accountId = AuthenticatedAccount.accountId(jwt);
        CustomerAddressResponse response = customerAddressService.createAddress(accountId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(response, "Delivery address added successfully."));
    }

    @GetMapping
    ResponseEntity<ApiResponse<List<CustomerAddressResponse>>> listAddresses(
            @AuthenticationPrincipal Jwt jwt) {
        UUID accountId = AuthenticatedAccount.accountId(jwt);
        List<CustomerAddressResponse> addresses = customerAddressService.listAddresses(accountId);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(addresses, "Delivery addresses fetched successfully."));
    }

    @GetMapping("/{addressId}")
    ResponseEntity<ApiResponse<CustomerAddressResponse>> getAddress(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID addressId) {
        UUID accountId = AuthenticatedAccount.accountId(jwt);
        CustomerAddressResponse address = customerAddressService.getAddress(accountId, addressId);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(address, "Delivery address fetched successfully."));
    }

    @PutMapping("/{addressId}")
    ResponseEntity<ApiResponse<CustomerAddressResponse>> updateAddress(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID addressId,
            @Valid @RequestBody UpdateAddressRequest request) {
        UUID accountId = AuthenticatedAccount.accountId(jwt);
        CustomerAddressResponse updated = customerAddressService.updateAddress(accountId, addressId, request);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(updated, "Delivery address updated successfully."));
    }

    @PatchMapping("/{addressId}/default")
    ResponseEntity<ApiResponse<CustomerAddressResponse>> setDefaultAddress(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID addressId) {
        UUID accountId = AuthenticatedAccount.accountId(jwt);
        CustomerAddressResponse updated = customerAddressService.setDefaultAddress(accountId, addressId);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(updated, "Default delivery address updated successfully."));
    }

    @DeleteMapping("/{addressId}")
    ResponseEntity<ApiResponse<Void>> deleteAddress(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID addressId) {
        UUID accountId = AuthenticatedAccount.accountId(jwt);
        customerAddressService.deleteAddress(accountId, addressId);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Delivery address deleted successfully."));
    }
}
