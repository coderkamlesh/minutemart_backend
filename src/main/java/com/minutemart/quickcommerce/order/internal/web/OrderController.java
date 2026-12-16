package com.minutemart.quickcommerce.order.internal.web;

import com.minutemart.quickcommerce.order.internal.dto.CheckoutRequest;
import com.minutemart.quickcommerce.order.internal.dto.OrderHistory;
import com.minutemart.quickcommerce.order.internal.dto.OrderResponse;
import com.minutemart.quickcommerce.order.internal.enums.OrderStatus;
import com.minutemart.quickcommerce.order.internal.service.CheckoutService;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/customer/orders")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class OrderController {
    private final CheckoutService checkout;

    @PostMapping("/checkout")
    ResponseEntity<ApiResponse<OrderResponse>> submit(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CheckoutRequest request) {
        var order = checkout.checkout(AuthenticatedAccount.accountId(jwt), request);
        boolean pending = order.status() == OrderStatus.RESERVING || order.status() == OrderStatus.CONFIRMING
                || order.status() == OrderStatus.CANCELLING;
        return ResponseEntity.status(pending ? 202 : 200)
                .cacheControl(CacheControl.noStore()).body(ApiResponse.success(order, "Checkout status."));
    }

    @PostMapping("/{id}/cancel")
    ResponseEntity<ApiResponse<OrderResponse>> cancel(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        var order = checkout.cancel(AuthenticatedAccount.accountId(jwt), id);
        return ResponseEntity.status(order.status() == OrderStatus.CANCELLING ? 202 : 200)
                .cacheControl(CacheControl.noStore()).body(ApiResponse.success(order, "Cancellation status."));
    }

    @GetMapping("/{id}/history")
    ResponseEntity<ApiResponse<OrderHistory>> history(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        var history = checkout.history(AuthenticatedAccount.accountId(jwt), id);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(history, "Order history."));
    }

    @GetMapping("/{id}")
    ResponseEntity<ApiResponse<OrderResponse>> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        var order = checkout.get(AuthenticatedAccount.accountId(jwt), id);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(order, "Order status."));
    }
}
