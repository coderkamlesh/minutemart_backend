package com.minutemart.quickcommerce.seller.internal.web;

import com.minutemart.quickcommerce.seller.internal.dto.SellerChecklist;
import com.minutemart.quickcommerce.seller.internal.dto.SellerRegistrationResponse;
import com.minutemart.quickcommerce.seller.internal.dto.SellerStatusChange;
import com.minutemart.quickcommerce.seller.internal.service.SellerApprovalService;
import com.minutemart.quickcommerce.seller.internal.service.SellerReviewQuery;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.shared.security.AuthenticatedAccount;
import java.util.List;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/seller/registration")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SellerApprovalController {
    private final SellerReviewQuery reviews;
    private final SellerApprovalService approvals;

    @GetMapping("/checklist")
    ResponseEntity<ApiResponse<SellerChecklist>> checklist(@AuthenticationPrincipal Jwt jwt) {
        var result = reviews.ownerChecklist(AuthenticatedAccount.accountId(jwt));
        return SellerDocumentResponses.ok(result, "Seller checklist retrieved.");
    }

    @GetMapping("/history")
    ResponseEntity<ApiResponse<List<SellerStatusChange>>> history(@AuthenticationPrincipal Jwt jwt) {
        var result = reviews.ownerHistory(AuthenticatedAccount.accountId(jwt));
        return SellerDocumentResponses.ok(result, "Seller history retrieved.");
    }

    @PatchMapping("/submit")
    ResponseEntity<ApiResponse<SellerRegistrationResponse>> submit(@AuthenticationPrincipal Jwt jwt,
            @RequestParam long version) {
        var result = approvals.submit(AuthenticatedAccount.accountId(jwt), version);
        return SellerDocumentResponses.ok(result, "Application submitted.");
    }

    @PatchMapping("/reopen")
    ResponseEntity<ApiResponse<SellerRegistrationResponse>> reopen(@AuthenticationPrincipal Jwt jwt,
            @RequestParam long version) {
        var result = approvals.reopen(AuthenticatedAccount.accountId(jwt), version);
        return SellerDocumentResponses.ok(result, "Application reopened for correction.");
    }
}
