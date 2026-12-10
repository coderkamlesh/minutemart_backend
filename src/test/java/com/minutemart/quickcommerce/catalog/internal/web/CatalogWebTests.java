package com.minutemart.quickcommerce.catalog.internal.web;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minutemart.quickcommerce.catalog.internal.dto.CategoryResponse;
import com.minutemart.quickcommerce.catalog.internal.enums.CatalogStatus;
import com.minutemart.quickcommerce.catalog.internal.service.CatalogAdminService;
import com.minutemart.quickcommerce.catalog.internal.service.CatalogQueryService;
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
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = {CatalogStorefrontController.class, CatalogAdminController.class})
@Import({SecurityConfig.class, JwtConfig.class, JwtAuthenticationConfig.class, GlobalExceptionHandler.class})
@ActiveProfiles("dev")
class CatalogWebTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CatalogQueryService catalogQueryService;

    @MockitoBean
    private CatalogAdminService catalogAdminService;

    @Test
    void publicCategoriesEndpointAllowsAnonymousAccess() throws Exception {
        UUID categoryId = UUID.randomUUID();
        when(catalogQueryService.listActiveCategories()).thenReturn(List.of(
                CategoryResponse.builder()
                        .id(categoryId)
                        .name("Dairy & Bakery")
                        .slug("dairy-bakery")
                        .displayOrder(1)
                        .status(CatalogStatus.ACTIVE)
                        .updatedAt(Instant.parse("2026-12-10T10:00:00Z"))
                        .build()));

        mockMvc.perform(get("/api/v1/catalog/categories"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.errorCode").value(nullValue()))
                .andExpect(jsonPath("$.data[0].slug").value("dairy-bakery"));
    }

    @Test
    void adminEndpointReturns401WhenUnauthenticated() throws Exception {
        mockMvc.perform(post("/api/v1/admin/catalog/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Dairy & Bakery",
                                  "slug": "dairy-bakery"
                                }
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminEndpointReturns403ForCustomerRole() throws Exception {
        mockMvc.perform(post("/api/v1/admin/catalog/categories")
                        .with(jwt()
                                .jwt(b -> b.subject(UUID.randomUUID().toString()).claim("roles", List.of("CUSTOMER")))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Dairy & Bakery",
                                  "slug": "dairy-bakery"
                                }
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminEndpointCreatesCategoryForAdminRole() throws Exception {
        UUID categoryId = UUID.randomUUID();
        when(catalogAdminService.createCategory(any())).thenReturn(
                CategoryResponse.builder()
                        .id(categoryId)
                        .name("Dairy & Bakery")
                        .slug("dairy-bakery")
                        .displayOrder(1)
                        .status(CatalogStatus.ACTIVE)
                        .updatedAt(Instant.parse("2026-12-10T10:00:00Z"))
                        .build());

        mockMvc.perform(post("/api/v1/admin/catalog/categories")
                        .with(jwt()
                                .jwt(b -> b.subject(UUID.randomUUID().toString()).claim("roles", List.of("ADMIN")))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Dairy & Bakery",
                                  "slug": "dairy-bakery",
                                  "displayOrder": 1
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.id").value(categoryId.toString()));
    }

    @Test
    void adminEndpointRejectsInvalidSlugWith400() throws Exception {
        mockMvc.perform(post("/api/v1/admin/catalog/categories")
                        .with(jwt()
                                .jwt(b -> b.subject(UUID.randomUUID().toString()).claim("roles", List.of("ADMIN")))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Dairy & Bakery",
                                  "slug": "Invalid Slug!"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }
}
