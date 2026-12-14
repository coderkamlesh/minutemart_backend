package com.minutemart.quickcommerce.seller.internal.web;

import com.minutemart.quickcommerce.seller.internal.dto.CreateListingRequest;
import com.minutemart.quickcommerce.seller.internal.dto.ListingChange;
import com.minutemart.quickcommerce.seller.internal.dto.ListingPage;
import com.minutemart.quickcommerce.seller.internal.dto.ListingPrice;
import com.minutemart.quickcommerce.seller.internal.dto.ListingReason;
import com.minutemart.quickcommerce.seller.internal.dto.ListingResponse;
import com.minutemart.quickcommerce.seller.internal.enums.ListingStatus;
import com.minutemart.quickcommerce.seller.internal.service.SellerListingQuery;
import com.minutemart.quickcommerce.seller.internal.service.SellerListingService;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.shared.security.AuthenticatedAccount;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/sellers/{sellerId}/listings")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SellerListingAdminController {
    private final SellerListingService listings;
    private final SellerListingQuery query;

    @PostMapping
    ResponseEntity<ApiResponse<ListingResponse>> create(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID sellerId,
            @Valid @RequestBody CreateListingRequest request) {
        var result = listings.createForSeller(sellerId, AuthenticatedAccount.accountId(jwt), request);
        return SellerDocumentResponses.ok(result, "Offer submitted for approval.");
    }

    @GetMapping
    ResponseEntity<ApiResponse<ListingPage<ListingResponse>>> list(@PathVariable UUID sellerId,
            @RequestParam(required = false) ListingStatus status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return SellerDocumentResponses.ok(query.list(sellerId, status, page, size), "Listings retrieved.");
    }

    @GetMapping("/{id}")
    ResponseEntity<ApiResponse<ListingResponse>> get(@PathVariable UUID sellerId, @PathVariable UUID id) {
        return SellerDocumentResponses.ok(query.get(sellerId, id), "Listing retrieved.");
    }

    @GetMapping("/{id}/history")
    ResponseEntity<ApiResponse<ListingPage<ListingChange>>> history(@PathVariable UUID sellerId,
            @PathVariable UUID id, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var result = query.history(sellerId, id, page, size);
        return SellerDocumentResponses.ok(result, "Listing history retrieved.");
    }

    @PatchMapping("/{id}/approve")
    ResponseEntity<ApiResponse<ListingResponse>> approve(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID sellerId,
            @PathVariable UUID id, @RequestParam long version,
            @Valid @RequestBody ListingPrice request) {
        var result = listings.approve(sellerId, AuthenticatedAccount.accountId(jwt), id, version, request.supplyPrice());
        return SellerDocumentResponses.ok(result, "Offer approved.");
    }

    @PatchMapping("/{id}/reject")
    ResponseEntity<ApiResponse<ListingResponse>> reject(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID sellerId,
            @PathVariable UUID id, @RequestParam long version,
            @Valid @RequestBody ListingReason request) {
        var result = listings.reject(sellerId, AuthenticatedAccount.accountId(jwt), id, version, request.reason());
        return SellerDocumentResponses.ok(result, "Proposal rejected.");
    }

    @PatchMapping("/{id}/deactivate")
    ResponseEntity<ApiResponse<ListingResponse>> deactivateForSeller(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID sellerId,
            @PathVariable UUID id, @RequestParam long version,
            @Valid @RequestBody ListingReason request) {
        var result = listings.deactivateForSeller(sellerId, AuthenticatedAccount.accountId(jwt), id, version, request.reason());
        return SellerDocumentResponses.ok(result, "Listing deactivated.");
    }

    @PatchMapping("/{id}/reactivate")
    ResponseEntity<ApiResponse<ListingResponse>> reactivate(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID sellerId,
            @PathVariable UUID id, @RequestParam long version) {
        var result = listings.reactivate(sellerId, AuthenticatedAccount.accountId(jwt), id, version);
        return SellerDocumentResponses.ok(result, "Listing reactivated.");
    }
}
