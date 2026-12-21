package com.minutemart.quickcommerce.delivery.internal.web;

import com.minutemart.quickcommerce.delivery.internal.dto.DeliveryProof;
import com.minutemart.quickcommerce.delivery.internal.dto.PartnerTrip;
import com.minutemart.quickcommerce.delivery.internal.dto.ReturnProof;
import com.minutemart.quickcommerce.delivery.internal.dto.ReturnRequest;
import com.minutemart.quickcommerce.delivery.internal.dto.TripCompleteRequest;
import com.minutemart.quickcommerce.delivery.internal.dto.TripFailureRequest;
import com.minutemart.quickcommerce.delivery.internal.dto.TripProgress;
import com.minutemart.quickcommerce.delivery.internal.dto.TripReceipt;
import com.minutemart.quickcommerce.delivery.internal.dto.TripStartRequest;
import com.minutemart.quickcommerce.delivery.internal.service.CustomerTripService;
import com.minutemart.quickcommerce.delivery.internal.service.PartnerTripService;
import com.minutemart.quickcommerce.delivery.internal.service.ReturnConfirmationService;
import com.minutemart.quickcommerce.fulfillment.api.PackageReturnApi;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.shared.security.AuthenticatedAccount;
import jakarta.validation.Valid;
import java.util.Set;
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
@RequestMapping("/api/v1")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class TripController {
    private static final String PARTNER = "/delivery/me/assignments/{assignmentId}";
    private static final String CUSTOMER = "/customer/orders/{orderId}";

    private final PartnerTripService partners;
    private final CustomerTripService customers;
    private final ReturnConfirmationService returns;

    @GetMapping(PARTNER + "/trip")
    ResponseEntity<ApiResponse<PartnerTrip>> trip(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID assignmentId) {
        return ok(partners.get(AuthenticatedAccount.accountId(jwt), roles(jwt), assignmentId), "Trip retrieved.");
    }

    @PostMapping(PARTNER + "/start")
    ResponseEntity<ApiResponse<TripReceipt>> start(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID assignmentId,
            @Valid @RequestBody TripStartRequest request) {
        return ok(partners.start(AuthenticatedAccount.accountId(jwt), roles(jwt), assignmentId, request.operationId()),
                "Trip started.");
    }

    @PostMapping(PARTNER + "/fail")
    ResponseEntity<ApiResponse<TripReceipt>> fail(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID assignmentId,
            @Valid @RequestBody TripFailureRequest request) {
        return ok(partners.fail(AuthenticatedAccount.accountId(jwt), roles(jwt), assignmentId, request),
                "Delivery attempt recorded.");
    }

    @PostMapping(PARTNER + "/retry")
    ResponseEntity<ApiResponse<TripReceipt>> retry(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID assignmentId,
            @Valid @RequestBody TripStartRequest request) {
        return ok(partners.retry(AuthenticatedAccount.accountId(jwt), roles(jwt), assignmentId, request.operationId()),
                "Delivery retry started.");
    }

    @PostMapping(PARTNER + "/complete")
    ResponseEntity<ApiResponse<TripReceipt>> complete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID assignmentId,
            @Valid @RequestBody TripCompleteRequest request) {
        return ok(partners.complete(AuthenticatedAccount.accountId(jwt), roles(jwt), assignmentId, request),
                "Delivery completed.");
    }

    @PostMapping(PARTNER + "/return-proof")
    ResponseEntity<ApiResponse<ReturnProof>> returnProof(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID assignmentId) {
        return ok(partners.returnProof(AuthenticatedAccount.accountId(jwt), roles(jwt), assignmentId),
                "Return proof issued.");
    }

    @PostMapping("/stores/{storeId}/packages/{packageId}/return")
    ResponseEntity<ApiResponse<PackageReturnApi.Receipt>> receiveReturn(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID storeId, @PathVariable UUID packageId,
            @Valid @RequestBody ReturnRequest request) {
        return ok(returns.confirm(storeId, packageId, AuthenticatedAccount.accountId(jwt), roles(jwt), request),
                "Return received.");
    }

    @GetMapping(CUSTOMER + "/delivery")
    ResponseEntity<ApiResponse<TripProgress>> delivery(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID orderId) {
        return ok(customers.get(AuthenticatedAccount.accountId(jwt), roles(jwt), orderId), "Delivery retrieved.");
    }

    @PostMapping(CUSTOMER + "/delivery-proof")
    ResponseEntity<ApiResponse<DeliveryProof>> proof(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID orderId) {
        return ok(customers.issue(AuthenticatedAccount.accountId(jwt), roles(jwt), orderId), "Delivery proof issued.");
    }

    private Set<String> roles(Jwt jwt) {
        var roles = jwt.getClaimAsStringList("roles");
        return roles == null ? Set.of() : Set.copyOf(roles);
    }

    private static <T> ResponseEntity<ApiResponse<T>> ok(T data, String message) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore().cachePrivate())
                .body(ApiResponse.success(data, message));
    }
}
