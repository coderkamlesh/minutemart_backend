package com.minutemart.quickcommerce.seller.internal.web;

import com.minutemart.quickcommerce.seller.internal.dto.SellerDocumentResponse;
import com.minutemart.quickcommerce.seller.internal.dto.SellerDocumentUpload;
import com.minutemart.quickcommerce.seller.internal.enums.SellerDocumentType;
import com.minutemart.quickcommerce.seller.internal.service.SellerDocumentService;
import com.minutemart.quickcommerce.seller.internal.service.SellerDocumentStorage;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.shared.security.AuthenticatedAccount;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/seller/documents")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SellerDocumentController {
    private final SellerDocumentService documents;
    private final SellerDocumentStorage storage;

    @PutMapping(value = "/{documentType}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<ApiResponse<SellerDocumentResponse>> upload(
            @AuthenticationPrincipal Jwt jwt, @PathVariable SellerDocumentType documentType,
            @Valid @RequestPart("metadata") SellerDocumentUpload metadata,
            @RequestPart("file") MultipartFile file) throws IOException {
        try (var input = file.getInputStream()) {
            var saved = storage.upload(AuthenticatedAccount.accountId(jwt), documentType, metadata, input);
            return SellerDocumentResponses.ok(saved, "Document uploaded.");
        }
    }

    @GetMapping
    ResponseEntity<ApiResponse<List<SellerDocumentResponse>>> list(@AuthenticationPrincipal Jwt jwt) {
        return SellerDocumentResponses.ok(documents.list(sellerId(jwt)), "Documents retrieved.");
    }

    @GetMapping("/{documentId}")
    ResponseEntity<ApiResponse<SellerDocumentResponse>> get(
            @AuthenticationPrincipal Jwt jwt, @PathVariable UUID documentId) {
        return SellerDocumentResponses.ok(documents.get(sellerId(jwt), documentId), "Document retrieved.");
    }

    @GetMapping("/{documentId}/content")
    ResponseEntity<Resource> download(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID documentId) {
        return SellerDocumentResponses.attachment(storage.download(sellerId(jwt), documentId));
    }

    @DeleteMapping("/{documentId}")
    ResponseEntity<ApiResponse<Void>> delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID documentId) {
        documents.delete(AuthenticatedAccount.accountId(jwt), documentId);
        return SellerDocumentResponses.ok(null, "Document removed.");
    }

    private UUID sellerId(Jwt jwt) {
        return documents.sellerId(AuthenticatedAccount.accountId(jwt));
    }
}
