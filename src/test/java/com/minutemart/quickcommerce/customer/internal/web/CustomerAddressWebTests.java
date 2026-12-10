package com.minutemart.quickcommerce.customer.internal.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minutemart.quickcommerce.customer.api.AddressLabel;
import com.minutemart.quickcommerce.customer.internal.dto.CustomerAddressResponse;
import com.minutemart.quickcommerce.customer.internal.exception.CustomerException;
import com.minutemart.quickcommerce.customer.internal.service.CustomerAddressService;
import com.minutemart.quickcommerce.identity.internal.config.JwtAuthenticationConfig;
import com.minutemart.quickcommerce.identity.internal.config.JwtConfig;
import com.minutemart.quickcommerce.identity.internal.config.SecurityConfig;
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
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = CustomerAddressController.class)
@Import({SecurityConfig.class, JwtConfig.class, JwtAuthenticationConfig.class, GlobalExceptionHandler.class})
@ActiveProfiles("dev")
class CustomerAddressWebTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CustomerAddressService customerAddressService;

    @Test
    void unauthenticatedRequestReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/customer/addresses"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void nonCustomerRoleReturns403() throws Exception {
        UUID accountId = UUID.randomUUID();
        JwtRequestPostProcessor riderJwt = jwt()
                .jwt(b -> b.subject(accountId.toString()).claim("roles", List.of("DELIVERY_PARTNER")))
                .authorities(new SimpleGrantedAuthority("ROLE_DELIVERY_PARTNER"));

        mockMvc.perform(get("/api/v1/customer/addresses").with(riderJwt))
                .andExpect(status().isForbidden());
    }

    @Test
    void createAddressReturns201WithEnvelopeAndNoStore() throws Exception {
        UUID accountId = UUID.randomUUID();
        UUID addressId = UUID.randomUUID();
        CustomerAddressResponse response = sampleResponse(addressId, true);

        when(customerAddressService.createAddress(eq(accountId), any())).thenReturn(response);

        mockMvc.perform(post("/api/v1/customer/addresses")
                        .with(customerJwt(accountId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validAddressJson()))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.errorCode").value(nullValue()))
                .andExpect(jsonPath("$.data.id").value(addressId.toString()))
                .andExpect(jsonPath("$.data.isDefault").value(true));
    }

    @Test
    void createAddressRejectsInvalidPayloadWith400() throws Exception {
        UUID accountId = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/customer/addresses")
                        .with(customerJwt(accountId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "label": "HOME",
                                  "recipientName": " ",
                                  "recipientPhone": "12345",
                                  "addressLine1": "Flat 402",
                                  "city": "Noida",
                                  "state": "Uttar Pradesh",
                                  "postalCode": "000123",
                                  "latitude": 120.0,
                                  "longitude": 77.36
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    @Test
    void createAddressReturns409WhenLimitExceeded() throws Exception {
        UUID accountId = UUID.randomUUID();
        when(customerAddressService.createAddress(eq(accountId), any()))
                .thenThrow(CustomerException.addressLimitExceeded());

        mockMvc.perform(post("/api/v1/customer/addresses")
                        .with(customerJwt(accountId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validAddressJson()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.errorCode").value("ADDRESS_LIMIT_EXCEEDED"));
    }

    @Test
    void listAddressesReturns200() throws Exception {
        UUID accountId = UUID.randomUUID();
        UUID addressId = UUID.randomUUID();
        when(customerAddressService.listAddresses(accountId)).thenReturn(List.of(sampleResponse(addressId, true)));

        mockMvc.perform(get("/api/v1/customer/addresses").with(customerJwt(accountId)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data[0].id").value(addressId.toString()));
    }

    @Test
    void getAddressReturns404WhenNotFound() throws Exception {
        UUID accountId = UUID.randomUUID();
        UUID addressId = UUID.randomUUID();
        when(customerAddressService.getAddress(accountId, addressId))
                .thenThrow(CustomerException.addressNotFound());

        mockMvc.perform(get("/api/v1/customer/addresses/{addressId}", addressId).with(customerJwt(accountId)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.errorCode").value("ADDRESS_NOT_FOUND"));
    }

    @Test
    void updateAddressReturns200() throws Exception {
        UUID accountId = UUID.randomUUID();
        UUID addressId = UUID.randomUUID();
        when(customerAddressService.updateAddress(eq(accountId), eq(addressId), any()))
                .thenReturn(sampleResponse(addressId, true));

        mockMvc.perform(put("/api/v1/customer/addresses/{addressId}", addressId)
                        .with(customerJwt(accountId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validAddressJson()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.id").value(addressId.toString()));
    }

    @Test
    void setDefaultAddressReturns200() throws Exception {
        UUID accountId = UUID.randomUUID();
        UUID addressId = UUID.randomUUID();
        when(customerAddressService.setDefaultAddress(accountId, addressId))
                .thenReturn(sampleResponse(addressId, true));

        mockMvc.perform(patch("/api/v1/customer/addresses/{addressId}/default", addressId)
                        .with(customerJwt(accountId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.isDefault").value(true));
    }

    @Test
    void deleteAddressReturns200() throws Exception {
        UUID accountId = UUID.randomUUID();
        UUID addressId = UUID.randomUUID();
        doNothing().when(customerAddressService).deleteAddress(accountId, addressId);

        mockMvc.perform(delete("/api/v1/customer/addresses/{addressId}", addressId)
                        .with(customerJwt(accountId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    private static JwtRequestPostProcessor customerJwt(UUID accountId) {
        return jwt()
                .jwt(b -> b.subject(accountId.toString()).claim("roles", List.of("CUSTOMER")))
                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }

    private static String validAddressJson() {
        return """
                {
                  "label": "HOME",
                  "recipientName": "Aarav Sharma",
                  "recipientPhone": "9876543210",
                  "addressLine1": "Flat 402, Green Heights",
                  "addressLine2": "Sector 62",
                  "landmark": "Near Metro Station",
                  "city": "Noida",
                  "state": "Uttar Pradesh",
                  "postalCode": "201309",
                  "countryCode": "IN",
                  "latitude": 28.627981,
                  "longitude": 77.364857,
                  "deliveryInstructions": "Ring doorbell twice",
                  "isDefault": true
                }
                """;
    }

    private static CustomerAddressResponse sampleResponse(UUID addressId, boolean isDefault) {
        Instant now = Instant.parse("2026-12-10T10:00:00Z");
        return CustomerAddressResponse.builder()
                .id(addressId)
                .label(AddressLabel.HOME)
                .recipientName("Aarav Sharma")
                .recipientPhone("9876543210")
                .addressLine1("Flat 402, Green Heights")
                .addressLine2("Sector 62")
                .landmark("Near Metro Station")
                .city("Noida")
                .state("Uttar Pradesh")
                .postalCode("201309")
                .countryCode("IN")
                .latitude(new BigDecimal("28.627981"))
                .longitude(new BigDecimal("77.364857"))
                .deliveryInstructions("Ring doorbell twice")
                .isDefault(isDefault)
                .createdAt(now)
                .updatedAt(now)
                .build();
    }
}
