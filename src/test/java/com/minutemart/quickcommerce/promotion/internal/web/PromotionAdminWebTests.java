package com.minutemart.quickcommerce.promotion.internal.web;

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
import com.minutemart.quickcommerce.promotion.api.DiscountType;
import com.minutemart.quickcommerce.promotion.internal.dto.EndPromotionRequest;
import com.minutemart.quickcommerce.promotion.internal.dto.PromotionHistoryResponse;
import com.minutemart.quickcommerce.promotion.internal.dto.PromotionPage;
import com.minutemart.quickcommerce.promotion.internal.dto.PromotionResponse;
import com.minutemart.quickcommerce.promotion.internal.dto.SchedulePromotionRequest;
import com.minutemart.quickcommerce.promotion.internal.enums.PromotionErrorCode;
import com.minutemart.quickcommerce.promotion.internal.enums.PromotionHistoryAction;
import com.minutemart.quickcommerce.promotion.internal.enums.PromotionStatus;
import com.minutemart.quickcommerce.promotion.internal.exception.PromotionException;
import com.minutemart.quickcommerce.promotion.internal.service.PromotionService;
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

@WebMvcTest(controllers = PromotionAdminController.class)
@Import({SecurityConfig.class, JwtConfig.class, JwtAuthenticationConfig.class, GlobalExceptionHandler.class})
@ActiveProfiles("dev")
class PromotionAdminWebTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PromotionService promotionService;

    @Test
    void unauthenticatedRequestReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/admin/promotions"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void nonAdminRoleReturns403() throws Exception {
        UUID accountId = UUID.randomUUID();
        JwtRequestPostProcessor customerJwt = jwt()
                .jwt(b -> b.subject(accountId.toString()).claim("roles", List.of("CUSTOMER")))
                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));

        mockMvc.perform(get("/api/v1/admin/promotions").with(customerJwt))
                .andExpect(status().isForbidden());
    }

    @Test
    void scheduleReturns201WithEnvelopeAndNoStore() throws Exception {
        UUID admin = UUID.randomUUID();
        UUID store = UUID.randomUUID();
        UUID sku = UUID.randomUUID();
        PromotionResponse response = response(store, sku, admin, PromotionStatus.ENABLED);
        when(promotionService.schedule(any(SchedulePromotionRequest.class), eq(admin))).thenReturn(response);

        mockMvc.perform(post("/api/v1/admin/promotions")
                        .with(adminJwt(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "storeId": "%s",
                                  "skuId": "%s",
                                  "name": "Weekend 10%%",
                                  "discountType": "PERCENTAGE",
                                  "discountValue": 10.00,
                                  "maxDiscount": 20.00,
                                  "effectiveFrom": "2030-01-01T00:00:00Z"
                                }
                                """.formatted(store, sku)))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.errorCode").value(nullValue()))
                .andExpect(jsonPath("$.data.id").value(response.id().toString()))
                .andExpect(jsonPath("$.data.name").value("Weekend 10%"))
                .andExpect(jsonPath("$.data.discountType").value("PERCENTAGE"))
                .andExpect(jsonPath("$.data.discountValue").value(10.0))
                .andExpect(jsonPath("$.data.currency").value("INR"))
                .andExpect(jsonPath("$.data.status").value("ENABLED"))
                .andExpect(jsonPath("$.data.version").value(0));
    }

    @Test
    void scheduleRejectsInvalidPayloadWith400() throws Exception {
        UUID admin = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/admin/promotions")
                        .with(adminJwt(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"skuId": "%s", "discountType": "FLAT", "discountValue": 4.00,
                                 "effectiveFrom": "2030-01-01T00:00:00Z"}
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    @Test
    void scheduleReturns400WhenDomainRuleIsInvalid() throws Exception {
        UUID admin = UUID.randomUUID();
        when(promotionService.schedule(any(SchedulePromotionRequest.class), eq(admin)))
                .thenThrow(new PromotionException(HttpStatus.BAD_REQUEST, PromotionErrorCode.PROMOTION_INVALID));

        mockMvc.perform(post("/api/v1/admin/promotions")
                        .with(adminJwt(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "storeId": "%s",
                                  "skuId": "%s",
                                  "name": "Bad offer",
                                  "discountType": "FLAT",
                                  "discountValue": 4.00,
                                  "maxDiscount": 2.00,
                                  "effectiveFrom": "2030-01-01T00:00:00Z"
                                }
                                """.formatted(UUID.randomUUID(), UUID.randomUUID())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.errorCode").value("PROMOTION_INVALID"));
    }

    @Test
    void listReturnsPageEnvelope() throws Exception {
        UUID admin = UUID.randomUUID();
        PromotionResponse response = response(UUID.randomUUID(), UUID.randomUUID(), admin, PromotionStatus.ENABLED);
        when(promotionService.list(any(), any(), any(), eq(0), eq(20)))
                .thenReturn(new PromotionPage(List.of(response), 0, 20, 1));

        mockMvc.perform(get("/api/v1/admin/promotions").with(adminJwt(admin)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("private")))
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.items[0].id").value(response.id().toString()))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    void getAndHistoryReturnEnvelopes() throws Exception {
        UUID admin = UUID.randomUUID();
        UUID promotionId = UUID.randomUUID();
        PromotionResponse response = response(UUID.randomUUID(), UUID.randomUUID(), admin, PromotionStatus.ENABLED);
        when(promotionService.get(promotionId)).thenReturn(response);
        when(promotionService.history(promotionId)).thenReturn(List.of(history(promotionId, admin)));

        mockMvc.perform(get("/api/v1/admin/promotions/{id}", promotionId).with(adminJwt(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(response.id().toString()));
        mockMvc.perform(get("/api/v1/admin/promotions/{id}/history", promotionId).with(adminJwt(admin)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("private")))
                .andExpect(jsonPath("$.data[0].action").value("SCHEDULED"))
                .andExpect(jsonPath("$.data[0].promotionId").value(promotionId.toString()));
    }

    @Test
    void endReturns200() throws Exception {
        UUID admin = UUID.randomUUID();
        UUID promotionId = UUID.randomUUID();
        PromotionResponse response = response(UUID.randomUUID(), UUID.randomUUID(), admin, PromotionStatus.ENABLED);
        when(promotionService.end(eq(promotionId), eq(0L), any(EndPromotionRequest.class), eq(admin)))
                .thenReturn(response);

        mockMvc.perform(patch("/api/v1/admin/promotions/{id}/end", promotionId)
                        .with(adminJwt(admin))
                        .param("version", "0")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"effectiveUntil\":\"2030-03-01T00:00:00Z\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.id").value(response.id().toString()));
    }

    @Test
    void disableReturns200AndStaleVersionReturns409() throws Exception {
        UUID admin = UUID.randomUUID();
        UUID promotionId = UUID.randomUUID();
        when(promotionService.disable(eq(promotionId), eq(0L), eq(admin)))
                .thenReturn(response(UUID.randomUUID(), UUID.randomUUID(), admin, PromotionStatus.DISABLED));

        mockMvc.perform(patch("/api/v1/admin/promotions/{id}/disable", promotionId)
                        .with(adminJwt(admin))
                        .param("version", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("DISABLED"));
        mockMvc.perform(patch("/api/v1/admin/promotions/{id}/disable", promotionId)
                        .with(adminJwt(admin)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));

        UUID staleId = UUID.randomUUID();
        when(promotionService.disable(eq(staleId), eq(1L), eq(admin)))
                .thenThrow(new PromotionException(HttpStatus.CONFLICT, PromotionErrorCode.PROMOTION_VERSION_CONFLICT));
        mockMvc.perform(patch("/api/v1/admin/promotions/{id}/disable", staleId)
                        .with(adminJwt(admin))
                        .param("version", "1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.errorCode").value("PROMOTION_VERSION_CONFLICT"));
    }

    private static JwtRequestPostProcessor adminJwt(UUID accountId) {
        return jwt()
                .jwt(b -> b.subject(accountId.toString()).claim("roles", List.of("ADMIN")))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    private static PromotionResponse response(UUID store, UUID sku, UUID admin, PromotionStatus status) {
        Instant from = Instant.parse("2030-01-01T00:00:00Z");
        Instant created = Instant.parse("2029-12-01T00:00:00Z");
        return PromotionResponse.builder()
                .id(UUID.randomUUID())
                .storeId(store)
                .skuId(sku)
                .name("Weekend 10%")
                .discountType(DiscountType.PERCENTAGE)
                .discountValue(new BigDecimal("10.00"))
                .maxDiscount(new BigDecimal("20.00"))
                .currency("INR")
                .effectiveFrom(from)
                .effectiveUntil(null)
                .status(status)
                .createdBy(admin)
                .updatedBy(admin)
                .createdAt(created)
                .updatedAt(created)
                .version(0)
                .build();
    }

    private static PromotionHistoryResponse history(UUID promotionId, UUID admin) {
        Instant from = Instant.parse("2030-01-01T00:00:00Z");
        Instant recorded = Instant.parse("2029-12-01T00:00:00Z");
        return PromotionHistoryResponse.builder()
                .id(UUID.randomUUID())
                .promotionId(promotionId)
                .action(PromotionHistoryAction.SCHEDULED)
                .name("Weekend 10%")
                .discountType(DiscountType.PERCENTAGE)
                .discountValue(new BigDecimal("10.00"))
                .maxDiscount(new BigDecimal("20.00"))
                .currency("INR")
                .effectiveFrom(from)
                .effectiveUntil(null)
                .status(PromotionStatus.ENABLED)
                .actorId(admin)
                .recordedAt(recorded)
                .build();
    }
}
