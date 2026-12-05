package com.minutemart.quickcommerce.customer.internal.web;

import com.minutemart.quickcommerce.customer.internal.dto.CompleteRegistrationRequest;
import com.minutemart.quickcommerce.customer.internal.dto.CompleteRegistrationResponse;
import com.minutemart.quickcommerce.customer.internal.entity.Customer;
import com.minutemart.quickcommerce.customer.internal.service.CustomerRegistrationService;
import com.minutemart.quickcommerce.identity.api.IssuedSessionResult;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import com.minutemart.quickcommerce.shared.web.ClientIpResolver;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/customer/registration")
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class CustomerRegistrationController {

    private final CustomerRegistrationService customerRegistrationService;

    @PostMapping("/complete")
    ResponseEntity<ApiResponse<CompleteRegistrationResponse>> completeRegistration(
            @Valid @RequestBody CompleteRegistrationRequest request,
            HttpServletRequest httpRequest) {
        CustomerRegistrationService.RegistrationCompletionResult result =
                customerRegistrationService.completeRegistration(request, ClientIpResolver.resolve(httpRequest));

        Customer customer = result.customer();
        IssuedSessionResult session = result.session();

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, session.refreshCookieHeader())
                .body(ApiResponse.success(CompleteRegistrationResponse.builder()
                        .accessToken(session.accessToken())
                        .tokenType("Bearer")
                        .expiresInSeconds(session.expiresInSeconds())
                        .accountId(session.accountId())
                        .customerId(customer.getId())
                        .firstName(customer.getFirstName())
                        .lastName(customer.getLastName())
                        .dateOfBirth(customer.getDateOfBirth())
                        .build(), "Registration completed successfully."));
    }
}
