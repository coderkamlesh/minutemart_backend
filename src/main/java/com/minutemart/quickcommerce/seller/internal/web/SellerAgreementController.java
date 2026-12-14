package com.minutemart.quickcommerce.seller.internal.web;

import com.minutemart.quickcommerce.seller.internal.dto.AgreementReason;
import com.minutemart.quickcommerce.seller.internal.dto.AgreementResponse;
import com.minutemart.quickcommerce.seller.internal.service.AgreementPdfStorage;
import com.minutemart.quickcommerce.seller.internal.service.SellerAgreementService;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.shared.security.AuthenticatedAccount;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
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
@RequestMapping("/api/v1/seller/agreements")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SellerAgreementController {
    private final SellerAgreementService agreements;
    private final AgreementPdfStorage pdfs;

    @GetMapping
    ResponseEntity<ApiResponse<List<AgreementResponse>>> history(@AuthenticationPrincipal Jwt jwt) {
        return SellerDocumentResponses.ok(agreements.ownerHistory(AuthenticatedAccount.accountId(jwt)),
                "Agreement history retrieved.");
    }

    @GetMapping("/{id}")
    ResponseEntity<ApiResponse<AgreementResponse>> get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return SellerDocumentResponses.ok(agreements.ownerGet(AuthenticatedAccount.accountId(jwt), id), "Agreement retrieved.");
    }

    @GetMapping("/{id}/document")
    ResponseEntity<Resource> download(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        var file = pdfs.forOwner(AuthenticatedAccount.accountId(jwt), id);
        return SellerDocumentResponses.attachment("application/pdf", file.sizeBytes(), file.source());
    }

    @PatchMapping("/{id}/accept")
    ResponseEntity<ApiResponse<AgreementResponse>> accept(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version) {
        var result = agreements.accept(AuthenticatedAccount.accountId(jwt), id, version);
        return SellerDocumentResponses.ok(result, "Agreement accepted.");
    }

    @PatchMapping("/{id}/reject")
    ResponseEntity<ApiResponse<AgreementResponse>> reject(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id, @RequestParam long version, @Valid @RequestBody AgreementReason request) {
        var result = agreements.reject(AuthenticatedAccount.accountId(jwt), id, version, request.reason());
        return SellerDocumentResponses.ok(result, "Agreement rejected.");
    }
}
