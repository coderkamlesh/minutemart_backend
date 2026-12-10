package com.minutemart.quickcommerce.customer.internal.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minutemart.quickcommerce.customer.internal.dto.CustomerProfileResponse;
import com.minutemart.quickcommerce.customer.internal.enums.CustomerStatus;
import com.minutemart.quickcommerce.customer.internal.service.CustomerProfileService;
import com.minutemart.quickcommerce.identity.internal.config.JwtAuthenticationConfig;
import com.minutemart.quickcommerce.identity.internal.config.JwtConfig;
import com.minutemart.quickcommerce.identity.internal.config.SecurityConfig;
import com.minutemart.quickcommerce.shared.exception.GlobalExceptionHandler;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = CustomerProfileController.class)
@Import({SecurityConfig.class, JwtConfig.class, JwtAuthenticationConfig.class, GlobalExceptionHandler.class})
@ActiveProfiles("dev")
class CustomerProfileWebTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CustomerProfileService customerProfileService;

    @Test
    void unauthenticatedGetProfileReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/customer/profile"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getProfileReturns200WithNoStore() throws Exception {
        UUID accountId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        when(customerProfileService.getProfile(accountId)).thenReturn(sampleProfile(customerId, accountId));

        mockMvc.perform(get("/api/v1/customer/profile").with(customerJwt(accountId)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.errorCode").value(nullValue()))
                .andExpect(jsonPath("$.data.customerId").value(customerId.toString()))
                .andExpect(jsonPath("$.data.firstName").value("Aarav"));
    }

    @Test
    void updateProfileReturns200() throws Exception {
        UUID accountId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        when(customerProfileService.updateProfile(eq(accountId), any()))
                .thenReturn(sampleProfile(customerId, accountId));

        mockMvc.perform(put("/api/v1/customer/profile")
                        .with(customerJwt(accountId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "Aarav",
                                  "lastName": "Sharma",
                                  "dateOfBirth": "1998-05-14",
                                  "profileImageUrl": "https://cdn.minutemart.in/avatars/aarav.png"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.customerId").value(customerId.toString()));
    }

    @Test
    void updateProfileRejectsInvalidUrlAndBlankFirstName() throws Exception {
        UUID accountId = UUID.randomUUID();

        mockMvc.perform(put("/api/v1/customer/profile")
                        .with(customerJwt(accountId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstName": "  ",
                                  "dateOfBirth": "1998-05-14",
                                  "profileImageUrl": "ftp://invalid-url"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    private static JwtRequestPostProcessor customerJwt(UUID accountId) {
        return jwt()
                .jwt(b -> b.subject(accountId.toString()).claim("roles", List.of("CUSTOMER")))
                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }

    private static CustomerProfileResponse sampleProfile(UUID customerId, UUID accountId) {
        Instant now = Instant.parse("2026-12-10T10:00:00Z");
        return CustomerProfileResponse.builder()
                .customerId(customerId)
                .accountId(accountId)
                .firstName("Aarav")
                .lastName("Sharma")
                .profileImageUrl("https://cdn.minutemart.in/avatars/aarav.png")
                .dateOfBirth(LocalDate.of(1998, 5, 14))
                .status(CustomerStatus.ACTIVE)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }
}
