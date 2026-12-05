package com.minutemart.quickcommerce.customer.internal.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minutemart.quickcommerce.customer.internal.entity.Customer;
import com.minutemart.quickcommerce.customer.internal.service.CustomerRegistrationService;
import com.minutemart.quickcommerce.identity.api.IssuedSessionResult;
import com.minutemart.quickcommerce.identity.internal.config.JwtAuthenticationConfig;
import com.minutemart.quickcommerce.identity.internal.config.JwtConfig;
import com.minutemart.quickcommerce.identity.internal.config.SecurityConfig;
import com.minutemart.quickcommerce.shared.exception.GlobalExceptionHandler;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.MethodArgumentNotValidException;

@WebMvcTest(controllers = CustomerRegistrationController.class)
@Import({SecurityConfig.class, JwtConfig.class, JwtAuthenticationConfig.class, GlobalExceptionHandler.class})
@ActiveProfiles("dev")
class CustomerRegistrationWebTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CustomerRegistrationService customerRegistrationService;

    @Test
    void completeRegistrationReturns200WithAccessTokenAndRefreshCookie() throws Exception {
        UUID accountId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        Customer customer = new Customer(accountId, "Aarav", "Sharma", LocalDate.of(1998, 5, 14), Instant.now());
        ReflectionTestUtils.setField(customer, "id", customerId);
        IssuedSessionResult session = new IssuedSessionResult(
                accountId, "jwt-access", 600,
                "mm_refresh=rawtoken; Path=/api/v1/identity/auth; HttpOnly; SameSite=Lax");

        when(customerRegistrationService.completeRegistration(any(), any()))
                .thenReturn(new CustomerRegistrationService.RegistrationCompletionResult(customer, session));

        mockMvc.perform(post("/api/v1/customer/registration/complete")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "registrationToken": "reg-token",
                                  "firstName": "Aarav",
                                  "lastName": "Sharma",
                                  "dateOfBirth": "1998-05-14",
                                  "deviceId": "web"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, containsString("mm_refresh=")))
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.message").value("Registration completed successfully."))
                .andExpect(jsonPath("$.errorCode").value(nullValue()))
                .andExpect(jsonPath("$.data.accessToken").value("jwt-access"))
                .andExpect(jsonPath("$.data.customerId").value(customerId.toString()))
                .andExpect(jsonPath("$.data.firstName").value("Aarav"));
    }

    @Test
    void completeRegistrationRejectsFutureDateOfBirthAndBlankFirstName() throws Exception {
        String futureDate = LocalDate.now().plusDays(1).toString();

        mockMvc.perform(post("/api/v1/customer/registration/complete")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "registrationToken": "reg-token",
                                  "firstName": "   ",
                                  "dateOfBirth": "%s"
                                }
                                """.formatted(futureDate)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.data").value(nullValue()))
                .andExpect(jsonPath("$.message").value("Request validation failed."))
                .andExpect(result -> {
                    assertThat(result.getResolvedException()).isInstanceOf(MethodArgumentNotValidException.class);
                    MethodArgumentNotValidException exception =
                            (MethodArgumentNotValidException) result.getResolvedException();
                    assertThat(exception.getBindingResult().getFieldError("firstName")).isNotNull();
                    assertThat(exception.getBindingResult().getFieldError("dateOfBirth")).isNotNull();
                });
    }
}
