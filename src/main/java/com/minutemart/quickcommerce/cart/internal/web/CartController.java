package com.minutemart.quickcommerce.cart.internal.web;

import com.minutemart.quickcommerce.cart.internal.dto.AddCartItemRequest;
import com.minutemart.quickcommerce.cart.internal.dto.CartResponse;
import com.minutemart.quickcommerce.cart.internal.dto.SetCartAddressRequest;
import com.minutemart.quickcommerce.cart.internal.dto.SetCartItemRequest;
import com.minutemart.quickcommerce.cart.internal.service.CartService;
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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/customer/cart")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class CartController {
    private final CartService cartService;

    @GetMapping
    ResponseEntity<ApiResponse<CartResponse>> getCart(@AuthenticationPrincipal Jwt jwt) {
        return ok(cartService.getCart(AuthenticatedAccount.accountId(jwt)), "Cart fetched successfully.");
    }

    @PutMapping("/address")
    ResponseEntity<ApiResponse<CartResponse>> setAddress(@AuthenticationPrincipal Jwt jwt,
            @RequestParam long expectedRevision, @Valid @RequestBody SetCartAddressRequest request) {
        return ok(cartService.setAddress(AuthenticatedAccount.accountId(jwt), expectedRevision, request),
                "Cart address updated.");
    }

    @PostMapping("/items")
    ResponseEntity<ApiResponse<CartResponse>> addItem(@AuthenticationPrincipal Jwt jwt,
            @RequestParam long expectedRevision, @Valid @RequestBody AddCartItemRequest request) {
        return ok(cartService.addItem(AuthenticatedAccount.accountId(jwt), expectedRevision, request),
                "Cart item added.");
    }

    @PutMapping("/items/{skuId}")
    ResponseEntity<ApiResponse<CartResponse>> setItemQuantity(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID skuId, @RequestParam long expectedRevision,
            @Valid @RequestBody SetCartItemRequest request) {
        return ok(cartService.setItemQuantity(AuthenticatedAccount.accountId(jwt), expectedRevision, skuId, request),
                "Cart item quantity updated.");
    }

    @DeleteMapping("/items/{skuId}")
    ResponseEntity<ApiResponse<CartResponse>> removeItem(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID skuId, @RequestParam long expectedRevision) {
        return ok(cartService.removeItem(AuthenticatedAccount.accountId(jwt), expectedRevision, skuId),
                "Cart item removed.");
    }

    @DeleteMapping("/items")
    ResponseEntity<ApiResponse<CartResponse>> clearItems(@AuthenticationPrincipal Jwt jwt,
            @RequestParam long expectedRevision) {
        return ok(cartService.clearItems(AuthenticatedAccount.accountId(jwt), expectedRevision),
                "Cart cleared.");
    }

    private static <T> ResponseEntity<ApiResponse<T>> ok(T data, String message) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(data, message));
    }
}
