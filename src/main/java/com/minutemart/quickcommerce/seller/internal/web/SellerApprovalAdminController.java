package com.minutemart.quickcommerce.seller.internal.web;

import com.minutemart.quickcommerce.seller.internal.dto.SellerChecklist;
import com.minutemart.quickcommerce.seller.internal.dto.SellerClassification;
import com.minutemart.quickcommerce.seller.internal.dto.SellerDecisionReason;
import com.minutemart.quickcommerce.seller.internal.dto.SellerRegistrationResponse;
import com.minutemart.quickcommerce.seller.internal.dto.SellerReviewDetails;
import com.minutemart.quickcommerce.seller.internal.dto.SellerReviewPage;
import com.minutemart.quickcommerce.seller.internal.dto.SellerStatusChange;
import com.minutemart.quickcommerce.seller.internal.enums.SellerStatus;
import com.minutemart.quickcommerce.seller.internal.enums.SellerType;
import com.minutemart.quickcommerce.seller.internal.service.SellerApprovalService;
import com.minutemart.quickcommerce.seller.internal.service.SellerReviewQuery;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.shared.security.AuthenticatedAccount;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/sellers")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SellerApprovalAdminController {
    private final SellerReviewQuery reviews;
    private final SellerApprovalService approvals;

    @GetMapping("/{sellerId}/checklist")
    ResponseEntity<ApiResponse<SellerChecklist>> checklist(@PathVariable UUID sellerId) {
        var result = reviews.checklist(sellerId);
        return SellerDocumentResponses.ok(result, "Seller checklist retrieved.");
    }

    @GetMapping("/{sellerId}/history")
    ResponseEntity<ApiResponse<List<SellerStatusChange>>> history(@PathVariable UUID sellerId) {
        var result = reviews.history(sellerId);
        return SellerDocumentResponses.ok(result, "Seller history retrieved.");
    }

    @GetMapping
    ResponseEntity<ApiResponse<SellerReviewPage>> list(@RequestParam(required = false) SellerStatus status,
            @RequestParam(required = false) SellerType sellerType, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return SellerDocumentResponses.ok(reviews.list(status, sellerType, page, size), "Sellers retrieved.");
    }

    @GetMapping("/{sellerId}")
    ResponseEntity<ApiResponse<SellerReviewDetails>> details(@PathVariable UUID sellerId) {
        return SellerDocumentResponses.ok(reviews.details(sellerId), "Seller details retrieved.");
    }

    @PatchMapping("/{sellerId}/classification")
    ResponseEntity<ApiResponse<SellerRegistrationResponse>> classify(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID sellerId, @RequestParam long version,
            @Valid @RequestBody SellerClassification request) {
        var result = approvals.classify(sellerId, AuthenticatedAccount.accountId(jwt), version, request);
        return SellerDocumentResponses.ok(result, "Seller classification updated.");
    }

    @PatchMapping("/{sellerId}/approve")
    ResponseEntity<ApiResponse<SellerRegistrationResponse>> approve(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID sellerId, @RequestParam long version) {
        var result = approvals.approve(sellerId, AuthenticatedAccount.accountId(jwt), version);
        return SellerDocumentResponses.ok(result, "Seller approved.");
    }

    @PatchMapping("/{sellerId}/reject")
    ResponseEntity<ApiResponse<SellerRegistrationResponse>> reject(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID sellerId, @RequestParam long version,
            @Valid @RequestBody SellerDecisionReason request) {
        var result = approvals.reject(sellerId, AuthenticatedAccount.accountId(jwt), version, request.reason());
        return SellerDocumentResponses.ok(result, "Seller rejected.");
    }

    @PatchMapping("/{sellerId}/suspend")
    ResponseEntity<ApiResponse<SellerRegistrationResponse>> suspend(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID sellerId, @RequestParam long version,
            @Valid @RequestBody SellerDecisionReason request) {
        var result = approvals.suspend(sellerId, AuthenticatedAccount.accountId(jwt), version, request.reason());
        return SellerDocumentResponses.ok(result, "Seller suspended.");
    }

    @PatchMapping("/{sellerId}/reactivate")
    ResponseEntity<ApiResponse<SellerRegistrationResponse>> reactivate(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID sellerId, @RequestParam long version) {
        var result = approvals.reactivate(sellerId, AuthenticatedAccount.accountId(jwt), version);
        return SellerDocumentResponses.ok(result, "Seller reactivated.");
    }
}
