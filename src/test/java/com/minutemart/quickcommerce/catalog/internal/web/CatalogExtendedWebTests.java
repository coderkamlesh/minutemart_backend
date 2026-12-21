package com.minutemart.quickcommerce.catalog.internal.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minutemart.quickcommerce.catalog.api.SkuSnapshot;
import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.catalog.api.StorageType;
import com.minutemart.quickcommerce.catalog.api.UnitOfMeasure;
import com.minutemart.quickcommerce.catalog.internal.dto.ProductComplianceResponse;
import com.minutemart.quickcommerce.catalog.internal.dto.SkuBarcodeResponse;
import com.minutemart.quickcommerce.catalog.internal.enums.BarcodeType;
import com.minutemart.quickcommerce.catalog.internal.service.CatalogExtendedAdminService;
import com.minutemart.quickcommerce.catalog.internal.service.CatalogQueryService;
import com.minutemart.quickcommerce.identity.internal.config.JwtAuthenticationConfig;
import com.minutemart.quickcommerce.identity.internal.config.JwtConfig;
import com.minutemart.quickcommerce.identity.internal.config.SecurityConfig;
import com.minutemart.quickcommerce.shared.exception.GlobalExceptionHandler;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = CatalogExtendedAdminController.class)
@Import({SecurityConfig.class, JwtConfig.class, JwtAuthenticationConfig.class, GlobalExceptionHandler.class})
@ActiveProfiles("dev")
class CatalogExtendedWebTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CatalogExtendedAdminService catalogExtendedAdminService;

    @MockitoBean
    private CatalogQueryService catalogQueryService;

    @Test
    void addBarcodeReturns201ForAdmin() throws Exception {
        UUID skuId = UUID.randomUUID();
        UUID barcodeId = UUID.randomUUID();
        when(catalogExtendedAdminService.addSkuBarcode(eq(skuId), any()))
                .thenReturn(new SkuBarcodeResponse(barcodeId, "8901262010012", BarcodeType.EAN13, Instant.now()));

        mockMvc.perform(post("/api/v1/admin/catalog/skus/{skuId}/barcodes", skuId)
                        .with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "barcode": "8901262010012",
                                  "barcodeType": "EAN13"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.barcode").value("8901262010012"));
    }

    @Test
    void findSkuByBarcodeReturns200ForAdminAnd403ForCustomer() throws Exception {
        UUID skuId = UUID.randomUUID();
        SkuSnapshot snapshot = SkuSnapshot.builder()
                .id(skuId)
                .productId(UUID.randomUUID())
                .categoryId(UUID.randomUUID())
                .skuCode("AMUL-500")
                .name("Amul 500ml")
                .productName("Amul Taaza")
                .packQuantity(new BigDecimal("500"))
                .unitOfMeasure(UnitOfMeasure.ML)
                .storageType(StorageType.CHILLED)
                .perishable(true)
                .status(SkuStatus.ACTIVE)
                .build();
        when(catalogQueryService.findSkuByBarcode("8901262010012")).thenReturn(Optional.of(snapshot));

        mockMvc.perform(get("/api/v1/admin/catalog/skus/by-barcode/8901262010012").with(adminJwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.skuCode").value("AMUL-500"));

        mockMvc.perform(get("/api/v1/admin/catalog/skus/by-barcode/8901262010012")
                        .with(jwt()
                                .jwt(b -> b.subject(UUID.randomUUID().toString()).claim("roles", List.of("CUSTOMER")))
                                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void upsertComplianceReturns200ForAdmin() throws Exception {
        UUID productId = UUID.randomUUID();
        when(catalogExtendedAdminService.upsertProductCompliance(eq(productId), any()))
                .thenReturn(ProductComplianceResponse.builder()
                        .productId(productId)
                        .licenseNumber("10012021000071")
                        .nutritionalInformation(Map.of("energy", "58 kcal"))
                        .updatedAt(Instant.now())
                        .build());

        mockMvc.perform(put("/api/v1/admin/catalog/products/{productId}/compliance", productId)
                        .with(adminJwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "licenseNumber": "10012021000071",
                                  "ingredients": "Pasteurized Toned Milk",
                                  "nutritionalInformation": {
                                    "energy": "58 kcal"
                                  }
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.licenseNumber").value("10012021000071"));
    }

    private static JwtRequestPostProcessor adminJwt() {
        return jwt()
                .jwt(b -> b.subject(UUID.randomUUID().toString()).claim("roles", List.of("ADMIN")))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }
}
