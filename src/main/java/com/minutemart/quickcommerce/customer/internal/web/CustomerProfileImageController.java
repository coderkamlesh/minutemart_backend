package com.minutemart.quickcommerce.customer.internal.web;

import com.minutemart.quickcommerce.customer.internal.dto.CustomerProfileResponse;
import com.minutemart.quickcommerce.customer.internal.service.CustomerProfileImageService;
import com.minutemart.quickcommerce.customer.internal.service.CustomerProfileImageTransactions;
import com.minutemart.quickcommerce.shared.media.MediaResponses;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.shared.security.AuthenticatedAccount;
import java.io.IOException;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/v1/customer/profile")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class CustomerProfileImageController {
    private final CustomerProfileImageService images;
    private final CustomerProfileImageTransactions transactions;

    @PutMapping(value = "/image", consumes = "multipart/form-data")
    ResponseEntity<ApiResponse<CustomerProfileResponse>> upload(
            @AuthenticationPrincipal Jwt jwt, @RequestPart("file") MultipartFile file,
            @RequestParam String idempotencyKey) throws IOException {
        UUID accountId = AuthenticatedAccount.accountId(jwt);
        try (var input = file.getInputStream()) {
            images.upload(accountId, idempotencyKey, input);
            return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                    .body(ApiResponse.success(transactions.response(accountId), "Profile image uploaded successfully."));
        }
    }

    @DeleteMapping("/image")
    ResponseEntity<ApiResponse<Void>> delete(@AuthenticationPrincipal Jwt jwt) {
        images.clear(AuthenticatedAccount.accountId(jwt));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("Profile image deleted successfully."));
    }

    @GetMapping("/_managed-media/{mediaId}")
    ResponseEntity<Resource> read(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID mediaId) {
        return MediaResponses.privateImage(images.download(AuthenticatedAccount.accountId(jwt), mediaId));
    }
}
