package com.minutemart.quickcommerce.order.internal.web;

import com.minutemart.quickcommerce.order.internal.service.OrderPaymentService;
import com.minutemart.quickcommerce.payment.api.MockPaymentApi;
import com.minutemart.quickcommerce.payment.api.PaymentApi;
import com.minutemart.quickcommerce.payment.api.PaymentInitiationApi;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.shared.security.AuthenticatedAccount;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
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
@Profile("(dev | test) & !prod & !production")
@RequestMapping("/api/v1/customer/orders/{orderId}/payments")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class OrderPaymentController {
    private final OrderPaymentService service;

    record StartRequest(@NotBlank @Size(max = 100) String operationKey) {}
    record SimulationRequest(@NotNull MockPaymentApi.Scenario scenario, UUID refundId) {}

    @PostMapping
    ResponseEntity<ApiResponse<PaymentInitiationApi.Started>> start(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID orderId, @Valid @RequestBody StartRequest request) {
        var result = service.start(AuthenticatedAccount.accountId(jwt), orderId, request.operationKey());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(result, "Mock payment initiated."));
    }

    @GetMapping
    ResponseEntity<ApiResponse<PaymentApi.PaymentState>> status(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID orderId) {
        var result = service.status(AuthenticatedAccount.accountId(jwt), orderId);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(result, "Payment status."));
    }

    @PostMapping("/{attemptId}/simulate")
    ResponseEntity<ApiResponse<MockPaymentApi.Simulation>> simulate(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID orderId, @PathVariable UUID attemptId, @Valid @RequestBody SimulationRequest request) {
        var result = service.simulate(AuthenticatedAccount.accountId(jwt), orderId, attemptId,
                request.scenario(), request.refundId());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(result, "Mock payment scenario processed."));
    }
}
