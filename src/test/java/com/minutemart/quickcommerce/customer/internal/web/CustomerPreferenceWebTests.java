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

import com.minutemart.quickcommerce.customer.internal.dto.CustomerPreferenceResponse;
import com.minutemart.quickcommerce.customer.internal.enums.DietaryPreference;
import com.minutemart.quickcommerce.customer.internal.service.CustomerPreferenceService;
import com.minutemart.quickcommerce.identity.internal.config.JwtAuthenticationConfig;
import com.minutemart.quickcommerce.identity.internal.config.JwtConfig;
import com.minutemart.quickcommerce.identity.internal.config.SecurityConfig;
import com.minutemart.quickcommerce.shared.exception.GlobalExceptionHandler;
import java.time.Instant;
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

@WebMvcTest(controllers = CustomerPreferenceController.class)
@Import({SecurityConfig.class, JwtConfig.class, JwtAuthenticationConfig.class, GlobalExceptionHandler.class})
@ActiveProfiles("dev")
class CustomerPreferenceWebTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CustomerPreferenceService customerPreferenceService;

    @Test
    void unauthenticatedGetPreferencesReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/customer/preferences"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getPreferencesReturns200WithNoStore() throws Exception {
        UUID accountId = UUID.randomUUID();
        when(customerPreferenceService.getPreferences(accountId))
                .thenReturn(CustomerPreferenceResponse.defaults());

        mockMvc.perform(get("/api/v1/customer/preferences").with(customerJwt(accountId)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.errorCode").value(nullValue()))
                .andExpect(jsonPath("$.data.preferredLanguage").value("en"))
                .andExpect(jsonPath("$.data.marketingOptIn").value(false));
    }

    @Test
    void updatePreferencesReturns200() throws Exception {
        UUID accountId = UUID.randomUUID();
        CustomerPreferenceResponse response = new CustomerPreferenceResponse(
                "hi",
                true,
                List.of(DietaryPreference.VEG, DietaryPreference.JAIN),
                Instant.parse("2026-12-10T10:00:00Z"));
        when(customerPreferenceService.updatePreferences(eq(accountId), any())).thenReturn(response);

        mockMvc.perform(put("/api/v1/customer/preferences")
                        .with(customerJwt(accountId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "preferredLanguage": "hi",
                                  "marketingOptIn": true,
                                  "dietaryPreferences": ["VEG", "JAIN"]
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.preferredLanguage").value("hi"))
                .andExpect(jsonPath("$.data.dietaryPreferences[0]").value("VEG"));
    }

    @Test
    void updatePreferencesRejectsInvalidLanguageCode() throws Exception {
        UUID accountId = UUID.randomUUID();

        mockMvc.perform(put("/api/v1/customer/preferences")
                        .with(customerJwt(accountId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "preferredLanguage": "ENGLISH",
                                  "marketingOptIn": true,
                                  "dietaryPreferences": []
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
}
