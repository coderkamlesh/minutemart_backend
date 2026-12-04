package com.minutemart.quickcommerce.customer.internal.web;

import com.minutemart.quickcommerce.customer.internal.dto.CompleteRegistrationRequest;
import com.minutemart.quickcommerce.customer.internal.dto.CompleteRegistrationResponse;
import com.minutemart.quickcommerce.customer.internal.entity.Customer;
import com.minutemart.quickcommerce.customer.internal.service.CustomerRegistrationService;
import com.minutemart.quickcommerce.identity.api.IssuedSessionResult;
import com.minutemart.quickcommerce.shared.response.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/customer/registration")
class CustomerRegistrationController {

    private final CustomerRegistrationService customerRegistrationService;

    CustomerRegistrationController(CustomerRegistrationService customerRegistrationService) {
        this.customerRegistrationService = customerRegistrationService;
    }

    @PostMapping("/complete")
    ResponseEntity<ApiResponse<CompleteRegistrationResponse>> completeRegistration(
            @Valid @RequestBody CompleteRegistrationRequest request,
            HttpServletRequest httpRequest) {
        CustomerRegistrationService.RegistrationCompletionResult result =
                customerRegistrationService.completeRegistration(request, extractClientIp(httpRequest));

        Customer customer = result.customer();
        IssuedSessionResult session = result.session();

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, session.refreshCookieHeader())
                .body(ApiResponse.success(new CompleteRegistrationResponse(
                        session.accessToken(),
                        "Bearer",
                        session.expiresInSeconds(),
                        session.accountId(),
                        customer.getId(),
                        customer.getFirstName(),
                        customer.getLastName(),
                        customer.getDateOfBirth()), "Registration completed successfully."));
    }

    private static String extractClientIp(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();
        if (remoteAddr == null || remoteAddr.isBlank()) {
            return null;
        }
        return remoteAddr.length() <= 45 ? remoteAddr : remoteAddr.substring(0, 45);
    }
}
