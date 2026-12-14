package com.minutemart.quickcommerce.seller.internal.web;

import com.minutemart.quickcommerce.seller.internal.dto.AgreementReason;
import com.minutemart.quickcommerce.seller.internal.dto.AgreementResponse;
import com.minutemart.quickcommerce.seller.internal.dto.AgreementTerms;
import com.minutemart.quickcommerce.seller.internal.service.AgreementPdfStorage;
import com.minutemart.quickcommerce.seller.internal.service.SellerAgreementService;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/admin/sellers/{sellerId}/agreements")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SellerAgreementAdminController {
    private final SellerAgreementService agreements;
    private final AgreementPdfStorage pdfs;

    @GetMapping
    ResponseEntity<ApiResponse<List<AgreementResponse>>> history(@PathVariable UUID sellerId) {
        return SellerDocumentResponses.ok(agreements.history(sellerId),
                "Agreement history retrieved.");
    }

    @GetMapping("/{id}")
    ResponseEntity<ApiResponse<AgreementResponse>> get(@PathVariable UUID sellerId, @PathVariable UUID id) {
        return SellerDocumentResponses.ok(agreements.get(sellerId, id), "Agreement retrieved.");
    }

    @GetMapping("/{id}/document")
    ResponseEntity<Resource> download(@PathVariable UUID sellerId, @PathVariable UUID id) {
        var file = pdfs.forAdmin(sellerId, id);
        return SellerDocumentResponses.attachment("application/pdf", file.sizeBytes(), file.source());
    }

    @PostMapping
    ResponseEntity<ApiResponse<AgreementResponse>> create(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID sellerId, @Valid @RequestBody AgreementTerms terms) {
        var result = agreements.create(sellerId, AuthenticatedAccount.accountId(jwt), terms);
        return SellerDocumentResponses.ok(result, "Agreement draft created.");
    }

    @PutMapping("/{id}")
    ResponseEntity<ApiResponse<AgreementResponse>> revise(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID sellerId, @PathVariable UUID id, @RequestParam long version,
            @Valid @RequestBody AgreementTerms terms) {
        var result = agreements.revise(sellerId, id, AuthenticatedAccount.accountId(jwt), version, terms);
        return SellerDocumentResponses.ok(result, "Agreement revised. Upload the matching PDF.");
    }

    @PutMapping(value = "/{id}/document", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ResponseEntity<ApiResponse<AgreementResponse>> upload(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID sellerId, @PathVariable UUID id, @RequestParam long version,
            @RequestPart("file") MultipartFile file) throws IOException {
        try (var input = file.getInputStream()) {
            var result = pdfs.upload(sellerId, id, AuthenticatedAccount.accountId(jwt), version, input);
            return SellerDocumentResponses.ok(result, "Agreement PDF uploaded.");
        }
    }

    @PatchMapping("/{id}/send")
    ResponseEntity<ApiResponse<AgreementResponse>> send(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID sellerId, @PathVariable UUID id, @RequestParam long version) {
        var result = agreements.send(sellerId, id, AuthenticatedAccount.accountId(jwt), version);
        return SellerDocumentResponses.ok(result, "Agreement sent for acceptance.");
    }

    @PatchMapping("/{id}/terminate")
    ResponseEntity<ApiResponse<AgreementResponse>> terminate(@AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID sellerId, @PathVariable UUID id, @RequestParam long version,
            @Valid @RequestBody AgreementReason request) {
        var result = agreements.terminate(sellerId, id, AuthenticatedAccount.accountId(jwt), version, request.reason());
        return SellerDocumentResponses.ok(result, "Agreement terminated.");
    }
}
