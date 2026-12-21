package com.minutemart.quickcommerce.pricing.internal.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minutemart.quickcommerce.identity.internal.config.JwtAuthenticationConfig;
import com.minutemart.quickcommerce.identity.internal.config.JwtConfig;
import com.minutemart.quickcommerce.identity.internal.config.SecurityConfig;
import com.minutemart.quickcommerce.pricing.internal.dto.EndPriceRequest;
import com.minutemart.quickcommerce.pricing.internal.dto.PricePage;
import com.minutemart.quickcommerce.pricing.internal.dto.PriceResponse;
import com.minutemart.quickcommerce.pricing.internal.dto.SchedulePriceRequest;
import com.minutemart.quickcommerce.pricing.internal.enums.PricingErrorCode;
import com.minutemart.quickcommerce.pricing.internal.exception.PricingException;
import com.minutemart.quickcommerce.pricing.internal.service.PricingService;
import com.minutemart.quickcommerce.shared.exception.GlobalExceptionHandler;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = PricingAdminController.class)
@Import({SecurityConfig.class, JwtConfig.class, JwtAuthenticationConfig.class, GlobalExceptionHandler.class})
@ActiveProfiles("dev")
class PricingAdminWebTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PricingService pricingService;

    @Test
    void unauthenticatedRequestReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/admin/pricing/prices"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void nonAdminRoleReturns403() throws Exception {
        UUID accountId = UUID.randomUUID();
        JwtRequestPostProcessor customerJwt = jwt()
                .jwt(b -> b.subject(accountId.toString()).claim("roles", List.of("CUSTOMER")))
                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));

        mockMvc.perform(get("/api/v1/admin/pricing/prices").with(customerJwt))
                .andExpect(status().isForbidden());
    }

    @Test
    void scheduleReturns201WithEnvelopeAndNoStore() throws Exception {
        UUID admin = UUID.randomUUID();
        UUID store = UUID.randomUUID();
        UUID sku = UUID.randomUUID();
        PriceResponse response = response(store, sku, admin);
        when(pricingService.schedule(any(SchedulePriceRequest.class), eq(admin))).thenReturn(response);

        mockMvc.perform(post("/api/v1/admin/pricing/prices")
                        .with(adminJwt(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "storeId": "%s",
                                  "skuId": "%s",
                                  "amount": 42.50,
                                  "effectiveFrom": "2030-01-01T00:00:00Z"
                                }
                                """.formatted(store, sku)))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.errorCode").value(nullValue()))
                .andExpect(jsonPath("$.data.id").value(response.id().toString()))
                .andExpect(jsonPath("$.data.amount").value(42.5))
                .andExpect(jsonPath("$.data.currency").value("INR"))
                .andExpect(jsonPath("$.data.revision").value(1));
    }

    @Test
    void scheduleRejectsInvalidPayloadWith400() throws Exception {
        UUID admin = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/admin/pricing/prices")
                        .with(adminJwt(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"skuId": "%s", "amount": 42.50, "effectiveFrom": "2030-01-01T00:00:00Z"}
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    @Test
    void scheduleReturns409WhenIntervalOverlaps() throws Exception {
        UUID admin = UUID.randomUUID();
        when(pricingService.schedule(any(SchedulePriceRequest.class), eq(admin)))
                .thenThrow(new PricingException(HttpStatus.CONFLICT, PricingErrorCode.PRICE_OVERLAP));

        mockMvc.perform(post("/api/v1/admin/pricing/prices")
                        .with(adminJwt(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "storeId": "%s",
                                  "skuId": "%s",
                                  "amount": 42.50,
                                  "effectiveFrom": "2030-01-01T00:00:00Z"
                                }
                                """.formatted(UUID.randomUUID(), UUID.randomUUID())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.errorCode").value("PRICE_OVERLAP"));
    }

    @Test
    void listReturnsPageEnvelope() throws Exception {
        UUID admin = UUID.randomUUID();
        PriceResponse response = response(UUID.randomUUID(), UUID.randomUUID(), admin);
        when(pricingService.list(any(), any(), eq(0), eq(20)))
                .thenReturn(new PricePage(List.of(response), 0, 20, 1));

        mockMvc.perform(get("/api/v1/admin/pricing/prices").with(adminJwt(admin)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("private")))
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.items[0].id").value(response.id().toString()))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    void endReturns200() throws Exception {
        UUID admin = UUID.randomUUID();
        UUID priceId = UUID.randomUUID();
        PriceResponse response = response(UUID.randomUUID(), UUID.randomUUID(), admin);
        when(pricingService.end(eq(priceId), eq(0L), any(EndPriceRequest.class), eq(admin))).thenReturn(response);

        mockMvc.perform(patch("/api/v1/admin/pricing/prices/{id}/end", priceId)
                        .with(adminJwt(admin))
                        .param("version", "0")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"effectiveUntil\":\"2030-03-01T00:00:00Z\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.id").value(response.id().toString()));
    }

    private static JwtRequestPostProcessor adminJwt(UUID accountId) {
        return jwt()
                .jwt(b -> b.subject(accountId.toString()).claim("roles", List.of("ADMIN")))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    private static PriceResponse response(UUID store, UUID sku, UUID admin) {
        Instant from = Instant.parse("2030-01-01T00:00:00Z");
        Instant created = Instant.parse("2029-12-01T00:00:00Z");
        return new PriceResponse(UUID.randomUUID(), store, sku, 1, new BigDecimal("42.50"), "INR", from, null,
                admin, admin, created, created, 0);
    }
}
