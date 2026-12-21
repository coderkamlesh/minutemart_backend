package com.minutemart.quickcommerce.seller.internal.web;

import com.minutemart.quickcommerce.identity.api.SellerOnboardingApi;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.shared.web.ClientIpResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class SellerSessionController {
    private final SellerOnboardingApi onboarding;

    @PostMapping("/api/v1/seller/registration/session")
    ResponseEntity<ApiResponse<ApplicantSession>> start(
            @Valid @RequestBody StartSession request, HttpServletRequest httpRequest) {
        var session = onboarding.startApplicantSession(
                request.registrationToken(), request.deviceId(), ClientIpResolver.resolve(httpRequest));
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, session.refreshCookieHeader())
                .body(ApiResponse.success(new ApplicantSession(session.accessToken(), "Bearer",
                        session.expiresInSeconds(), session.accountId()), "Seller onboarding session started."));
    }

    record StartSession(@NotBlank @Size(max = 512) String registrationToken, @Size(max = 255) String deviceId) {}

    record ApplicantSession(String accessToken, String tokenType, long expiresInSeconds, UUID accountId) {}
}
