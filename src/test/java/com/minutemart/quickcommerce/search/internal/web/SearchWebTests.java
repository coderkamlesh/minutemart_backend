package com.minutemart.quickcommerce.search.internal.web;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minutemart.quickcommerce.catalog.api.UnitOfMeasure;
import com.minutemart.quickcommerce.identity.internal.config.JwtAuthenticationConfig;
import com.minutemart.quickcommerce.identity.internal.config.JwtConfig;
import com.minutemart.quickcommerce.identity.internal.config.SecurityConfig;
import com.minutemart.quickcommerce.search.internal.dto.SearchItem;
import com.minutemart.quickcommerce.search.internal.dto.SearchResponse;
import com.minutemart.quickcommerce.search.internal.dto.SearchServiceabilitySummary;
import com.minutemart.quickcommerce.search.internal.enums.SearchErrorCode;
import com.minutemart.quickcommerce.search.internal.exception.SearchException;
import com.minutemart.quickcommerce.search.internal.service.SearchService;
import com.minutemart.quickcommerce.serviceability.api.ServiceabilityOutcome;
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
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = SearchController.class)
@Import({SecurityConfig.class, JwtConfig.class, JwtAuthenticationConfig.class, GlobalExceptionHandler.class})
@ActiveProfiles("dev")
class SearchWebTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SearchService searchService;

    @Test
    void unauthenticatedRequestReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/customer/search").param("addressId", UUID.randomUUID().toString()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void nonCustomerRoleReturns403() throws Exception {
        JwtRequestPostProcessor riderJwt = jwt()
                .jwt(b -> b.subject(UUID.randomUUID().toString()).claim("roles", List.of("DELIVERY_PARTNER")))
                .authorities(new SimpleGrantedAuthority("ROLE_DELIVERY_PARTNER"));

        mockMvc.perform(get("/api/v1/customer/search")
                        .param("addressId", UUID.randomUUID().toString())
                        .with(riderJwt))
                .andExpect(status().isForbidden());
    }

    @Test
    void customerReceivesResultsWithoutCaching() throws Exception {
        UUID accountId = UUID.randomUUID();
        UUID addressId = UUID.randomUUID();
        UUID skuId = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();
        SearchResponse response = SearchResponse.builder()
                .serviceability(SearchServiceabilitySummary.builder()
                        .outcome(ServiceabilityOutcome.SERVICEABLE)
                        .storeId(storeId)
                        .postalCode("380015")
                        .coverageRevision(4L)
                        .build())
                .query("milk")
                .quoteTime(Instant.parse("2026-12-16T10:00:00Z"))
                .items(List.of(SearchItem.builder()
                        .skuId(skuId)
                        .skuName("Amul 500ml")
                        .productName("Amul Taaza")
                        .packQuantity(BigDecimal.ONE)
                        .unitOfMeasure(UnitOfMeasure.PIECE)
                        .availablePacks(5)
                        .basePrice(new BigDecimal("27.00"))
                        .discount(new BigDecimal("2.00"))
                        .netPrice(new BigDecimal("25.00"))
                        .currency("INR")
                        .priceRevision(1L)
                        .build()))
                .nextCursor("next")
                .hasMore(true)
                .build();
        when(searchService.search(eq(accountId), eq(addressId), eq("milk"), isNull(), eq(5)))
                .thenReturn(response);

        mockMvc.perform(get("/api/v1/customer/search")
                        .param("addressId", addressId.toString())
                        .param("q", "milk")
                        .param("limit", "5")
                        .with(customerJwt(accountId)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.serviceability.storeId").value(storeId.toString()))
                .andExpect(jsonPath("$.data.items[0].skuId").value(skuId.toString()))
                .andExpect(jsonPath("$.data.items[0].currency").value("INR"))
                .andExpect(jsonPath("$.data.items[0].availablePacks").value(5))
                .andExpect(jsonPath("$.data.nextCursor").value("next"));
    }

    @Test
    void invalidLimitReturns400() throws Exception {
        UUID accountId = UUID.randomUUID();
        when(searchService.search(any(), any(), any(), any(), eq(0)))
                .thenThrow(new SearchException(HttpStatus.BAD_REQUEST, SearchErrorCode.SEARCH_INVALID_LIMIT));

        mockMvc.perform(get("/api/v1/customer/search")
                        .param("addressId", UUID.randomUUID().toString())
                        .param("limit", "0")
                        .with(customerJwt(accountId)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.errorCode").value("SEARCH_INVALID_LIMIT"));
    }

    @Test
    void unknownAddressReturns404() throws Exception {
        UUID accountId = UUID.randomUUID();
        when(searchService.search(any(), any(), any(), any(), eq(20)))
                .thenThrow(new SearchException(HttpStatus.NOT_FOUND, SearchErrorCode.SEARCH_ADDRESS_NOT_FOUND));

        mockMvc.perform(get("/api/v1/customer/search")
                        .param("addressId", UUID.randomUUID().toString())
                        .with(customerJwt(accountId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("SEARCH_ADDRESS_NOT_FOUND"));
    }

    private static JwtRequestPostProcessor customerJwt(UUID accountId) {
        return jwt()
                .jwt(b -> b.subject(accountId.toString()).claim("roles", List.of("CUSTOMER")))
                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }
}
