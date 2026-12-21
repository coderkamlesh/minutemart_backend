package com.minutemart.quickcommerce.cart.internal.web;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minutemart.quickcommerce.cart.internal.dto.AddCartItemRequest;
import com.minutemart.quickcommerce.cart.internal.dto.CartLineResponse;
import com.minutemart.quickcommerce.cart.internal.dto.CartResponse;
import com.minutemart.quickcommerce.cart.internal.dto.CartServiceabilityResponse;
import com.minutemart.quickcommerce.cart.internal.dto.SetCartAddressRequest;
import com.minutemart.quickcommerce.cart.internal.dto.SetCartItemRequest;
import com.minutemart.quickcommerce.cart.internal.enums.CartErrorCode;
import com.minutemart.quickcommerce.cart.internal.enums.CartStatus;
import com.minutemart.quickcommerce.cart.internal.exception.CartException;
import com.minutemart.quickcommerce.cart.internal.service.CartService;
import com.minutemart.quickcommerce.identity.internal.config.JwtAuthenticationConfig;
import com.minutemart.quickcommerce.identity.internal.config.JwtConfig;
import com.minutemart.quickcommerce.identity.internal.config.SecurityConfig;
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
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = CartController.class)
@Import({SecurityConfig.class, JwtConfig.class, JwtAuthenticationConfig.class, GlobalExceptionHandler.class})
@ActiveProfiles("dev")
class CartWebTests {
    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CartService cartService;

    @Test
    void unauthenticatedRequestReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/customer/cart"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void nonCustomerRoleReturns403() throws Exception {
        JwtRequestPostProcessor adminJwt = jwt()
                .jwt(b -> b.subject(UUID.randomUUID().toString()).claim("roles", List.of("ADMIN")))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));

        mockMvc.perform(get("/api/v1/customer/cart").with(adminJwt))
                .andExpect(status().isForbidden());
    }

    @Test
    void getCartReturnsQuoteWithoutCaching() throws Exception {
        UUID accountId = UUID.randomUUID();
        CartResponse response = response();
        when(cartService.getCart(accountId)).thenReturn(response);

        mockMvc.perform(get("/api/v1/customer/cart").with(customerJwt(accountId)))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.revision").value(1))
                .andExpect(jsonPath("$.data.storeId").value(response.storeId().toString()))
                .andExpect(jsonPath("$.data.lines[0].skuId").value(response.lines().get(0).skuId().toString()))
                .andExpect(jsonPath("$.data.lines[0].quantity").value(2))
                .andExpect(jsonPath("$.data.total").value(90.0))
                .andExpect(jsonPath("$.data.fingerprint").value("abc123"));
    }

    @Test
    void setAddressReturnsUpdatedQuote() throws Exception {
        UUID accountId = UUID.randomUUID();
        UUID addressId = UUID.randomUUID();
        CartResponse response = response();
        when(cartService.setAddress(eq(accountId), eq(0L), any(SetCartAddressRequest.class)))
                .thenReturn(response);

        mockMvc.perform(put("/api/v1/customer/cart/address")
                        .param("expectedRevision", "0")
                        .with(customerJwt(accountId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"addressId": "%s", "replace": false}
                                """.formatted(addressId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.addressId").value(response.addressId().toString()));

        verify(cartService).setAddress(eq(accountId), eq(0L), any(SetCartAddressRequest.class));
    }

    @Test
    void setAddressRejectsMissingAddressWith400() throws Exception {
        UUID accountId = UUID.randomUUID();

        mockMvc.perform(put("/api/v1/customer/cart/address")
                        .param("expectedRevision", "0")
                        .with(customerJwt(accountId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"replace": false}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    @Test
    void setAddressReturns422WhenUnserviceable() throws Exception {
        UUID accountId = UUID.randomUUID();
        when(cartService.setAddress(eq(accountId), eq(0L), any(SetCartAddressRequest.class)))
                .thenThrow(new CartException(HttpStatus.UNPROCESSABLE_CONTENT,
                        CartErrorCode.CART_ADDRESS_UNSERVICEABLE));

        mockMvc.perform(put("/api/v1/customer/cart/address")
                        .param("expectedRevision", "0")
                        .with(customerJwt(accountId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"addressId": "%s", "replace": false}
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.errorCode").value("CART_ADDRESS_UNSERVICEABLE"));
    }

    @Test
    void addItemRejectsInvalidQuantityWith400() throws Exception {
        UUID accountId = UUID.randomUUID();

        mockMvc.perform(post("/api/v1/customer/cart/items")
                        .param("expectedRevision", "1")
                        .with(customerJwt(accountId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"skuId": "%s", "quantity": 0}
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    @Test
    void addItemReturns409OnStaleRevision() throws Exception {
        UUID accountId = UUID.randomUUID();
        when(cartService.addItem(eq(accountId), eq(1L), any(AddCartItemRequest.class)))
                .thenThrow(new CartException(HttpStatus.CONFLICT, CartErrorCode.CART_VERSION_CONFLICT));

        mockMvc.perform(post("/api/v1/customer/cart/items")
                        .param("expectedRevision", "1")
                        .with(customerJwt(accountId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"skuId": "%s", "quantity": 2}
                                """.formatted(UUID.randomUUID())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.errorCode").value("CART_VERSION_CONFLICT"));
    }

    @Test
    void setItemQuantityUpdatesCart() throws Exception {
        UUID accountId = UUID.randomUUID();
        UUID skuId = UUID.randomUUID();
        when(cartService.setItemQuantity(eq(accountId), eq(1L), eq(skuId), any(SetCartItemRequest.class)))
                .thenReturn(response());

        mockMvc.perform(put("/api/v1/customer/cart/items/" + skuId)
                        .param("expectedRevision", "1")
                        .with(customerJwt(accountId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"quantity": 3}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true));

        verify(cartService).setItemQuantity(eq(accountId), eq(1L), eq(skuId), any(SetCartItemRequest.class));
    }

    @Test
    void removeItemAndClearCartReturnUpdatedQuote() throws Exception {
        UUID accountId = UUID.randomUUID();
        UUID skuId = UUID.randomUUID();
        when(cartService.removeItem(eq(accountId), eq(1L), eq(skuId))).thenReturn(response());
        when(cartService.clearItems(eq(accountId), eq(1L))).thenReturn(response());

        mockMvc.perform(delete("/api/v1/customer/cart/items/" + skuId)
                        .param("expectedRevision", "1")
                        .with(customerJwt(accountId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true));

        mockMvc.perform(delete("/api/v1/customer/cart/items")
                        .param("expectedRevision", "1")
                        .with(customerJwt(accountId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true));

        verify(cartService).removeItem(eq(accountId), eq(1L), eq(skuId));
        verify(cartService).clearItems(eq(accountId), eq(1L));
    }

    private static CartResponse response() {
        UUID addressId = UUID.randomUUID();
        UUID storeId = UUID.randomUUID();
        UUID skuId = UUID.randomUUID();
        return CartResponse.builder()
                .cartId(UUID.randomUUID())
                .revision(1L)
                .status(CartStatus.ACTIVE)
                .addressId(addressId)
                .storeId(storeId)
                .serviceability(new CartServiceabilityResponse(
                        ServiceabilityOutcome.SERVICEABLE, storeId, 4L))
                .quoteTime(Instant.parse("2026-12-16T10:00:00Z"))
                .currency("INR")
                .lines(List.of(CartLineResponse.builder()
                        .skuId(skuId)
                        .skuName("Milk 500ml")
                        .productName("Milk")
                        .packQuantity(BigDecimal.ONE)
                        .unitOfMeasure("PIECE")
                        .imageUrl("/image.png")
                        .quantity(2)
                        .availablePacks(10L)
                        .valid(true)
                        .invalidReasons(List.of())
                        .basePrice(new BigDecimal("50.00"))
                        .baseAmount(new BigDecimal("100.00"))
                        .discount(new BigDecimal("10.00"))
                        .netAmount(new BigDecimal("90.00"))
                        .currency("INR")
                        .priceId(UUID.randomUUID())
                        .priceRevision(4L)
                        .promotionId(UUID.randomUUID())
                        .promotionVersion(2L)
                        .build()))
                .subtotal(new BigDecimal("100.00"))
                .discountTotal(new BigDecimal("10.00"))
                .deliveryFee(new BigDecimal("0.00"))
                .handlingFee(new BigDecimal("0.00"))
                .total(new BigDecimal("90.00"))
                .valid(true)
                .invalidReasons(List.of())
                .fingerprint("abc123")
                .build();
    }

    private static JwtRequestPostProcessor customerJwt(UUID accountId) {
        return jwt()
                .jwt(b -> b.subject(accountId.toString()).claim("roles", List.of("CUSTOMER")))
                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }
}
