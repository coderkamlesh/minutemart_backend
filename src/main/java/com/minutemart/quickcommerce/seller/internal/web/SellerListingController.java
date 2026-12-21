package com.minutemart.quickcommerce.seller.internal.web;

import com.minutemart.quickcommerce.seller.internal.dto.CreateListingRequest;
import com.minutemart.quickcommerce.seller.internal.dto.ListingChange;
import com.minutemart.quickcommerce.seller.internal.dto.ListingPage;
import com.minutemart.quickcommerce.seller.internal.dto.ListingPrice;
import com.minutemart.quickcommerce.seller.internal.dto.ListingReason;
import com.minutemart.quickcommerce.seller.internal.dto.ListingResponse;
import com.minutemart.quickcommerce.seller.internal.dto.ListingTerms;
import com.minutemart.quickcommerce.seller.internal.enums.ListingStatus;
import com.minutemart.quickcommerce.seller.internal.service.SellerListingQuery;
import com.minutemart.quickcommerce.seller.internal.service.SellerListingService;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/seller/listings")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SellerListingController {
    private final SellerListingService listings;
    private final SellerListingQuery query;

    @PostMapping
    ResponseEntity<ApiResponse<ListingResponse>> create(@AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateListingRequest request) {
        var result = listings.create(jwt, request);
        return SellerDocumentResponses.ok(result, "Listing draft created.");
    }

    @GetMapping
    ResponseEntity<ApiResponse<ListingPage<ListingResponse>>> list(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) ListingStatus status,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return SellerDocumentResponses.ok(query.mine(jwt, status, page, size), "Listings retrieved.");
    }

    @GetMapping("/{id}")
    ResponseEntity<ApiResponse<ListingResponse>> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return SellerDocumentResponses.ok(query.mine(jwt, id), "Listing retrieved.");
    }

    @GetMapping("/{id}/history")
    ResponseEntity<ApiResponse<ListingPage<ListingChange>>> history(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        var result = query.ownerHistory(jwt, id, page, size);
        return SellerDocumentResponses.ok(result, "Listing history retrieved.");
    }

    @PutMapping("/{id}")
    ResponseEntity<ApiResponse<ListingResponse>> edit(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version,
            @Valid @RequestBody ListingTerms request) {
        var result = listings.edit(jwt, id, version, request);
        return SellerDocumentResponses.ok(result, "Draft updated.");
    }

    @PatchMapping("/{id}/submit")
    ResponseEntity<ApiResponse<ListingResponse>> submit(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version) {
        var result = listings.submit(jwt, id, version);
        return SellerDocumentResponses.ok(result, "Listing submitted.");
    }

    @PatchMapping("/{id}/revise-price")
    ResponseEntity<ApiResponse<ListingResponse>> revisePrice(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version,
            @Valid @RequestBody ListingPrice request) {
        var result = listings.revisePrice(jwt, id, version, request.supplyPrice());
        return SellerDocumentResponses.ok(result, "Price submitted for review.");
    }

    @PatchMapping("/{id}/deactivate")
    ResponseEntity<ApiResponse<ListingResponse>> deactivate(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version,
            @Valid @RequestBody ListingReason request) {
        var result = listings.deactivate(jwt, id, version, request.reason());
        return SellerDocumentResponses.ok(result, "Listing deactivated.");
    }
}
