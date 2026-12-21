package com.minutemart.quickcommerce.seller.internal.web;

import com.minutemart.quickcommerce.seller.internal.dto.RejectSellerDocumentRequest;
import com.minutemart.quickcommerce.seller.internal.dto.SellerDocumentResponse;
import com.minutemart.quickcommerce.seller.internal.service.SellerDocumentService;
import com.minutemart.quickcommerce.seller.internal.service.SellerDocumentStorage;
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
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/sellers/{sellerId}/documents")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SellerDocumentAdminController {
    private final SellerDocumentService documents;
    private final SellerDocumentStorage storage;

    @GetMapping
    ResponseEntity<ApiResponse<List<SellerDocumentResponse>>> list(@PathVariable UUID sellerId) {
        return SellerDocumentResponses.ok(documents.list(sellerId), "Documents retrieved.");
    }

    @GetMapping("/{documentId}/content")
    ResponseEntity<Resource> download(@PathVariable UUID sellerId, @PathVariable UUID documentId) {
        return SellerDocumentResponses.attachment(storage.download(sellerId, documentId));
    }

    @PatchMapping("/{documentId}/verify")
    ResponseEntity<ApiResponse<SellerDocumentResponse>> verify(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID sellerId, @PathVariable UUID documentId) {
        var reviewed = documents.verify(sellerId, documentId, AuthenticatedAccount.accountId(jwt));
        return SellerDocumentResponses.ok(reviewed, "Document verified.");
    }

    @PatchMapping("/{documentId}/reject")
    ResponseEntity<ApiResponse<SellerDocumentResponse>> reject(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID sellerId, @PathVariable UUID documentId,
            @Valid @RequestBody RejectSellerDocumentRequest request) {
        var reviewed = documents.reject(sellerId, documentId, AuthenticatedAccount.accountId(jwt), request.reason());
        return SellerDocumentResponses.ok(reviewed, "Document rejected.");
    }
}
