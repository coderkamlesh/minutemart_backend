package com.minutemart.quickcommerce.identity.internal.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minutemart.quickcommerce.identity.api.IssuedSessionResult;
import com.minutemart.quickcommerce.identity.api.RoleName;
import com.minutemart.quickcommerce.identity.internal.config.JwtAuthenticationConfig;
import com.minutemart.quickcommerce.identity.internal.config.JwtConfig;
import com.minutemart.quickcommerce.identity.internal.config.SecurityConfig;
import com.minutemart.quickcommerce.identity.internal.enums.IdentityErrorCode;
import com.minutemart.quickcommerce.identity.internal.exception.IdentityException;
import com.minutemart.quickcommerce.identity.internal.exception.RateLimitExceededException;
import com.minutemart.quickcommerce.identity.internal.service.AccessTokenService;
import com.minutemart.quickcommerce.identity.internal.service.OtpAuthService;
import com.minutemart.quickcommerce.identity.internal.service.OtpRequestService;
import com.minutemart.quickcommerce.identity.internal.service.SessionLifecycleService;
import com.minutemart.quickcommerce.identity.internal.service.SessionRevocationService;
import com.minutemart.quickcommerce.shared.exception.GlobalExceptionHandler;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = AuthController.class)
@Import({
        SecurityConfig.class,
        JwtConfig.class,
        JwtAuthenticationConfig.class,
        RefreshCookieFactory.class,
        RefreshCookieReader.class,
        AccessTokenService.class,
        GlobalExceptionHandler.class,
        IdentityExceptionHandler.class
})
@ActiveProfiles("dev")
class AuthWebSecurityTests {

    private static final String ALLOWED_ORIGIN = "http://localhost:3000";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccessTokenService accessTokenService;

    @MockitoBean
    private OtpRequestService otpRequestService;

    @MockitoBean
    private OtpAuthService otpAuthService;

    @MockitoBean
    private SessionLifecycleService sessionLifecycleService;

    @MockitoBean
    private SessionRevocationService sessionRevocationService;

    @Test
    void requestOtpReturns202WithNoStoreCacheControl() throws Exception {
        UUID challengeId = UUID.randomUUID();
        Instant expiresAt = Instant.now().plusSeconds(300);
        when(otpRequestService.requestOtp(eq("9876543210"), any()))
                .thenReturn(new OtpRequestService.OtpRequestResult(challengeId, expiresAt, 60));

        mockMvc.perform(post("/api/v1/identity/auth/otp/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mobileNumber\":\"9876543210\"}"))
                .andExpect(status().isAccepted())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("OTP requested successfully."))
                .andExpect(jsonPath("$.errorCode").value(nullValue()))
                .andExpect(jsonPath("$.data.challengeId").value(challengeId.toString()))
                .andExpect(jsonPath("$.data.retryAfterSeconds").value(60));
    }

    @Test
    void requestOtpReturns429WithRetryAfterHeader() throws Exception {
        when(otpRequestService.requestOtp(eq("9876543210"), any()))
                .thenThrow(new RateLimitExceededException(IdentityErrorCode.OTP_COOLDOWN_ACTIVE, 42));

        mockMvc.perform(post("/api/v1/identity/auth/otp/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mobileNumber\":\"9876543210\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "42"))
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.data").value(nullValue()))
                .andExpect(jsonPath("$.message").value(IdentityErrorCode.OTP_COOLDOWN_ACTIVE.message()))
                .andExpect(jsonPath("$.errorCode").value("OTP_COOLDOWN_ACTIVE"));
    }

    @Test
    void invalidOtpReturnsBusinessErrorEnvelope() throws Exception {
        UUID challengeId = UUID.randomUUID();
        when(otpAuthService.verifyOtp(eq(challengeId), eq("123456"), eq(null), any()))
                .thenThrow(IdentityException.invalidOtp());

        mockMvc.perform(post("/api/v1/identity/auth/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":\"" + challengeId + "\",\"otp\":\"123456\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.data").value(nullValue()))
                .andExpect(jsonPath("$.message").value(IdentityErrorCode.INVALID_OTP.message()))
                .andExpect(jsonPath("$.errorCode").value("INVALID_OTP"));
    }

    @Test
    void malformedRequestReturnsErrorEnvelope() throws Exception {
        mockMvc.perform(post("/api/v1/identity/auth/otp/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.data").value(nullValue()))
                .andExpect(jsonPath("$.message").value("Malformed JSON request payload."))
                .andExpect(jsonPath("$.errorCode").value("MALFORMED_REQUEST"));
    }

    @Test
    void unexpectedFailureDoesNotExposeExceptionMessage() throws Exception {
        when(otpRequestService.requestOtp(eq("9876543210"), any()))
                .thenThrow(new IllegalStateException("Sensitive internal details"));

        mockMvc.perform(post("/api/v1/identity/auth/otp/request")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mobileNumber\":\"9876543210\"}"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.data").value(nullValue()))
                .andExpect(jsonPath("$.message").value("An unexpected error occurred."))
                .andExpect(jsonPath("$.errorCode").value("INTERNAL_ERROR"));
    }

    @Test
    void invalidBearerTokenReturnsSecurityErrorEnvelope() throws Exception {
        mockMvc.perform(post("/api/v1/identity/auth/logout-all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid-token"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.data").value(nullValue()))
                .andExpect(jsonPath("$.message").value("Authentication is required or the access token is invalid."))
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));
    }

    @Test
    void verifyOtpReturnsAuthenticatedWithRefreshCookie() throws Exception {
        UUID challengeId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();
        IssuedSessionResult session = new IssuedSessionResult(
                accountId, "jwt-access", 600,
                "mm_refresh=rawtoken; Path=/api/v1/identity/auth; HttpOnly; SameSite=Lax");
        when(otpAuthService.verifyOtp(eq(challengeId), eq("123456"), eq("web"), any()))
                .thenReturn(new OtpAuthService.OtpVerifyResult.Authenticated(session));

        mockMvc.perform(post("/api/v1/identity/auth/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":\"" + challengeId + "\",\"otp\":\"123456\",\"deviceId\":\"web\"}"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("mm_refresh=")))
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.status").value("AUTHENTICATED"))
                .andExpect(jsonPath("$.data.accessToken").value("jwt-access"))
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"));
    }

    @Test
    void verifyOtpReturnsRegistrationRequiredWithoutRefreshCookie() throws Exception {
        UUID challengeId = UUID.randomUUID();
        Instant expiresAt = Instant.now().plusSeconds(600);
        when(otpAuthService.verifyOtp(eq(challengeId), eq("123456"), eq(null), any()))
                .thenReturn(new OtpAuthService.OtpVerifyResult.RegistrationRequired("reg-token", expiresAt));

        mockMvc.perform(post("/api/v1/identity/auth/otp/verify")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"challengeId\":\"" + challengeId + "\",\"otp\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.status").value("REGISTRATION_REQUIRED"))
                .andExpect(jsonPath("$.data.registrationToken").value("reg-token"))
                .andExpect(jsonPath("$.data.accessToken").doesNotExist());
    }

    @Test
    void refreshRejectsMissingOrUntrustedOriginWith403() throws Exception {
        mockMvc.perform(post("/api/v1/identity/auth/refresh")
                        .cookie(new Cookie("mm_refresh", "rawtoken")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.errorCode").value("FORBIDDEN"));

        mockMvc.perform(post("/api/v1/identity/auth/refresh")
                        .header(HttpHeaders.ORIGIN, "https://evil.example.com")
                        .cookie(new Cookie("mm_refresh", "rawtoken")))
                .andExpect(status().isForbidden());
    }

    @Test
    void refreshAcceptsAllowedOriginAndReturnsRotatedCookie() throws Exception {
        UUID accountId = UUID.randomUUID();
        IssuedSessionResult rotated = new IssuedSessionResult(
                accountId, "new-jwt", 600,
                "mm_refresh=newtoken; Path=/api/v1/identity/auth; HttpOnly; SameSite=Lax");
        when(sessionLifecycleService.refresh("oldtoken")).thenReturn(rotated);

        mockMvc.perform(post("/api/v1/identity/auth/refresh")
                        .header(HttpHeaders.ORIGIN, ALLOWED_ORIGIN)
                        .cookie(new Cookie("mm_refresh", "oldtoken")))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("mm_refresh=newtoken")))
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.accessToken").value("new-jwt"));
    }

    @Test
    void logoutEnforcesOriginAndClearsCookie() throws Exception {
        when(sessionRevocationService.logout("oldtoken"))
                .thenReturn("mm_refresh=; Path=/api/v1/identity/auth; Max-Age=0; HttpOnly; SameSite=Lax");

        mockMvc.perform(post("/api/v1/identity/auth/logout"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/identity/auth/logout")
                        .header(HttpHeaders.ORIGIN, ALLOWED_ORIGIN)
                        .cookie(new Cookie("mm_refresh", "oldtoken")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data").value(nullValue()))
                .andExpect(jsonPath("$.message").value("Logged out successfully."))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));
    }

    @Test
    void logoutAllRequiresBearerJwtAndNeverFallsBackToCookie() throws Exception {
        mockMvc.perform(post("/api/v1/identity/auth/logout-all")
                        .cookie(new Cookie("mm_refresh", "rawtoken")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.errorCode").value("UNAUTHORIZED"));

        UUID accountId = UUID.randomUUID();
        String jwt = accessTokenService.issue(accountId, UUID.randomUUID(), List.of(RoleName.CUSTOMER), Instant.now());

        mockMvc.perform(post("/api/v1/identity/auth/logout-all")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data").value(nullValue()))
                .andExpect(jsonPath("$.message").value("Logged out from all sessions successfully."))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("Max-Age=0")));

        verify(sessionRevocationService).logoutAll(accountId);
    }
}
