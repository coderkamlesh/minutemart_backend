package com.minutemart.quickcommerce.identity.internal.web;

import com.minutemart.quickcommerce.identity.api.IssuedSessionResult;
import com.minutemart.quickcommerce.identity.internal.config.SecurityProperties;
import com.minutemart.quickcommerce.identity.internal.dto.AccessTokenResponse;
import com.minutemart.quickcommerce.identity.internal.dto.OtpRequestPayload;
import com.minutemart.quickcommerce.identity.internal.dto.OtpRequestResponse;
import com.minutemart.quickcommerce.identity.internal.dto.OtpVerifyPayload;
import com.minutemart.quickcommerce.identity.internal.dto.OtpVerifyResponse;
import com.minutemart.quickcommerce.identity.internal.exception.IdentityException;
import com.minutemart.quickcommerce.identity.internal.service.OtpAuthService;
import com.minutemart.quickcommerce.identity.internal.service.SessionLifecycleService;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/identity/auth")
class AuthController {

    private final OtpAuthService otpAuthService;
    private final SessionLifecycleService sessionLifecycleService;
    private final RefreshCookieFactory refreshCookieFactory;
    private final String refreshCookieName;

    AuthController(
            OtpAuthService otpAuthService,
            SessionLifecycleService sessionLifecycleService,
            RefreshCookieFactory refreshCookieFactory,
            SecurityProperties securityProperties) {
        this.otpAuthService = otpAuthService;
        this.sessionLifecycleService = sessionLifecycleService;
        this.refreshCookieFactory = refreshCookieFactory;
        this.refreshCookieName = securityProperties.refreshCookie().name();
    }

    @PostMapping("/otp/request")
    ResponseEntity<ApiResponse<OtpRequestResponse>> requestOtp(@Valid @RequestBody OtpRequestPayload request) {
        OtpAuthService.OtpRequestResult result = otpAuthService.requestOtp(request.mobileNumber());
        return ResponseEntity.status(HttpStatus.ACCEPTED)
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(new OtpRequestResponse(
                        result.challengeId(),
                        result.expiresAt(),
                        result.retryAfterSeconds()), "OTP requested successfully."));
    }

    @PostMapping("/otp/verify")
    ResponseEntity<ApiResponse<OtpVerifyResponse>> verifyOtp(
            @Valid @RequestBody OtpVerifyPayload request,
            HttpServletRequest httpRequest) {
        OtpAuthService.OtpVerifyResult result = otpAuthService.verifyOtp(
                request.challengeId(),
                request.otp(),
                request.deviceId(),
                extractClientIp(httpRequest));

        if (result instanceof OtpAuthService.OtpVerifyResult.Authenticated authenticated) {
            IssuedSessionResult session = authenticated.session();
            return ResponseEntity.ok()
                    .cacheControl(CacheControl.noStore())
                    .header(HttpHeaders.SET_COOKIE, session.refreshCookieHeader())
                    .body(ApiResponse.success(OtpVerifyResponse.authenticated(session), "Authentication successful."));
        }

        OtpAuthService.OtpVerifyResult.RegistrationRequired pending =
                (OtpAuthService.OtpVerifyResult.RegistrationRequired) result;
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(OtpVerifyResponse.registrationRequired(
                        pending.registrationToken(),
                        pending.expiresAt()), "OTP verified. Registration is required."));
    }

    @PostMapping("/refresh")
    ResponseEntity<ApiResponse<AccessTokenResponse>> refresh(HttpServletRequest httpRequest) {
        String rawRefreshToken = extractRefreshCookie(httpRequest);
        IssuedSessionResult session = sessionLifecycleService.refresh(rawRefreshToken);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, session.refreshCookieHeader())
                .body(ApiResponse.success(AccessTokenResponse.from(session), "Access token refreshed successfully."));
    }

    @PostMapping("/logout")
    ResponseEntity<ApiResponse<Void>> logout(HttpServletRequest httpRequest) {
        String rawRefreshToken = extractRefreshCookie(httpRequest);
        String clearCookieHeader = sessionLifecycleService.logout(rawRefreshToken);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, clearCookieHeader)
                .body(ApiResponse.success("Logged out successfully."));
    }

    @PostMapping("/logout-all")
    ResponseEntity<ApiResponse<Void>> logoutAll(@AuthenticationPrincipal Jwt jwt) {
        UUID accountId = parseAccountId(jwt);
        sessionLifecycleService.logoutAll(accountId);
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, refreshCookieFactory.clear().toString())
                .body(ApiResponse.success("Logged out from all sessions successfully."));
    }

    private String extractRefreshCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (refreshCookieName.equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private static UUID parseAccountId(Jwt jwt) {
        if (jwt == null || jwt.getSubject() == null) {
            throw IdentityException.invalidRefreshToken();
        }
        try {
            return UUID.fromString(jwt.getSubject());
        } catch (IllegalArgumentException ex) {
            throw IdentityException.invalidRefreshToken();
        }
    }

    private static String extractClientIp(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();
        if (remoteAddr == null || remoteAddr.isBlank()) {
            return null;
        }
        return remoteAddr.length() <= 45 ? remoteAddr : remoteAddr.substring(0, 45);
    }
}
