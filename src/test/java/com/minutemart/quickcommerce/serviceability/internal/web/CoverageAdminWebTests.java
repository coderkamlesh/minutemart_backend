package com.minutemart.quickcommerce.serviceability.internal.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minutemart.quickcommerce.identity.internal.config.JwtAuthenticationConfig;
import com.minutemart.quickcommerce.identity.internal.config.JwtConfig;
import com.minutemart.quickcommerce.identity.internal.config.SecurityConfig;
import com.minutemart.quickcommerce.serviceability.internal.dto.CoveragePage;
import com.minutemart.quickcommerce.serviceability.internal.dto.CoverageResponse;
import com.minutemart.quickcommerce.serviceability.internal.dto.CreateCoverageRequest;
import com.minutemart.quickcommerce.serviceability.internal.dto.UpdateCoverageRequest;
import com.minutemart.quickcommerce.serviceability.internal.enums.CoverageStatus;
import com.minutemart.quickcommerce.serviceability.internal.enums.ServiceabilityErrorCode;
import com.minutemart.quickcommerce.serviceability.internal.exception.ServiceabilityException;
import com.minutemart.quickcommerce.serviceability.internal.service.CoverageService;
import com.minutemart.quickcommerce.shared.exception.GlobalExceptionHandler;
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

@WebMvcTest(controllers = CoverageAdminController.class)
@Import({SecurityConfig.class, JwtConfig.class, JwtAuthenticationConfig.class, GlobalExceptionHandler.class})
@ActiveProfiles("dev")
class CoverageAdminWebTests {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CoverageService coverageService;

    @Test
    void unauthenticatedRequestReturns401() throws Exception {
        mockMvc.perform(get("/api/v1/admin/serviceability/coverage"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void nonAdminRoleReturns403() throws Exception {
        JwtRequestPostProcessor customerJwt = jwt()
                .jwt(b -> b.subject(UUID.randomUUID().toString()).claim("roles", List.of("CUSTOMER")))
                .authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));

        mockMvc.perform(get("/api/v1/admin/serviceability/coverage").with(customerJwt))
                .andExpect(status().isForbidden());
    }

    @Test
    void createReturns201WithEnvelopeAndNoStore() throws Exception {
        UUID admin = UUID.randomUUID();
        UUID store = UUID.randomUUID();
        CoverageResponse response = response(store, CoverageStatus.ACTIVE, 1L);
        when(coverageService.create(any(CreateCoverageRequest.class), eq(admin))).thenReturn(response);

        mockMvc.perform(post("/api/v1/admin/serviceability/coverage")
                        .with(adminJwt(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"countryCode\":\"IN\",\"postalCode\":\"380001\","
                                + "\"storeId\":\"" + store + "\",\"priority\":1}"))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.errorCode").value(nullValue()))
                .andExpect(jsonPath("$.data.id").value(response.id().toString()))
                .andExpect(jsonPath("$.data.countryCode").value("IN"))
                .andExpect(jsonPath("$.data.postalCode").value("380001"))
                .andExpect(jsonPath("$.data.storeId").value(store.toString()))
                .andExpect(jsonPath("$.data.priority").value(1))
                .andExpect(jsonPath("$.data.status").value("ACTIVE"))
                .andExpect(jsonPath("$.data.coverageRevision").value(1))
                .andExpect(jsonPath("$.data.version").value(0));
    }

    @Test
    void createRejectsInvalidPayloadWith400() throws Exception {
        mockMvc.perform(post("/api/v1/admin/serviceability/coverage")
                        .with(adminJwt(UUID.randomUUID()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"countryCode\":\"IN\",\"postalCode\":\"380001\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    @Test
    void createReturnsDomainErrors() throws Exception {
        UUID admin = UUID.randomUUID();
        when(coverageService.create(any(CreateCoverageRequest.class), eq(admin)))
                .thenThrow(new ServiceabilityException(HttpStatus.BAD_REQUEST,
                        ServiceabilityErrorCode.COVERAGE_INVALID));
        mockMvc.perform(post("/api/v1/admin/serviceability/coverage")
                        .with(adminJwt(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"countryCode\":\"US\",\"postalCode\":\"380001\","
                                + "\"storeId\":\"" + UUID.randomUUID() + "\",\"priority\":1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("COVERAGE_INVALID"));

        UUID missingStore = UUID.randomUUID();
        when(coverageService.create(any(CreateCoverageRequest.class), eq(admin)))
                .thenThrow(new ServiceabilityException(HttpStatus.NOT_FOUND,
                        ServiceabilityErrorCode.COVERAGE_STORE_NOT_FOUND));
        mockMvc.perform(post("/api/v1/admin/serviceability/coverage")
                        .with(adminJwt(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"countryCode\":\"IN\",\"postalCode\":\"380001\","
                                + "\"storeId\":\"" + missingStore + "\",\"priority\":1}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("COVERAGE_STORE_NOT_FOUND"));
    }

    @Test
    void listReturnsPageEnvelope() throws Exception {
        CoverageResponse response = response(UUID.randomUUID(), CoverageStatus.ACTIVE, 2L);
        when(coverageService.list(any(), any(), any(), any(), eq(0), eq(20)))
                .thenReturn(new CoveragePage(List.of(response), 0, 20, 1));

        mockMvc.perform(get("/api/v1/admin/serviceability/coverage").with(adminJwt(UUID.randomUUID())))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("private")))
                .andExpect(jsonPath("$.status").value(true))
                .andExpect(jsonPath("$.data.items[0].id").value(response.id().toString()))
                .andExpect(jsonPath("$.data.totalElements").value(1));
    }

    @Test
    void getReturnsEnvelopeAndUnknownIdIs404() throws Exception {
        UUID admin = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        CoverageResponse response = response(UUID.randomUUID(), CoverageStatus.ACTIVE, 3L);
        when(coverageService.get(id)).thenReturn(response);
        when(coverageService.get(UUID.fromString("00000000-0000-0000-0000-000000000000")))
                .thenThrow(new ServiceabilityException(HttpStatus.NOT_FOUND,
                        ServiceabilityErrorCode.COVERAGE_NOT_FOUND));

        mockMvc.perform(get("/api/v1/admin/serviceability/coverage/{id}", id).with(adminJwt(admin)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(response.id().toString()))
                .andExpect(jsonPath("$.data.coverageRevision").value(3));
        mockMvc.perform(get("/api/v1/admin/serviceability/coverage/{id}",
                        "00000000-0000-0000-0000-000000000000").with(adminJwt(admin)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("COVERAGE_NOT_FOUND"));
    }

    @Test
    void updatePriorityReturns200AndRequiresVersion() throws Exception {
        UUID admin = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        CoverageResponse response = response(UUID.randomUUID(), CoverageStatus.ACTIVE, 4L);
        when(coverageService.updatePriority(eq(id), eq(0L), any(UpdateCoverageRequest.class), eq(admin)))
                .thenReturn(response);

        mockMvc.perform(put("/api/v1/admin/serviceability/coverage/{id}", id)
                        .with(adminJwt(admin))
                        .param("version", "0")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"priority\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(response.id().toString()));

        mockMvc.perform(put("/api/v1/admin/serviceability/coverage/{id}", id)
                        .with(adminJwt(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"priority\":2}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"));
    }

    @Test
    void activateAndDeactivateReturn200() throws Exception {
        UUID admin = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        when(coverageService.activate(eq(id), eq(0L), eq(admin)))
                .thenReturn(response(UUID.randomUUID(), CoverageStatus.ACTIVE, 5L));
        when(coverageService.deactivate(eq(id), eq(1L), eq(admin)))
                .thenReturn(response(UUID.randomUUID(), CoverageStatus.INACTIVE, 6L));

        mockMvc.perform(patch("/api/v1/admin/serviceability/coverage/{id}/activate", id)
                        .with(adminJwt(admin)).param("version", "0"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACTIVE"));
        mockMvc.perform(patch("/api/v1/admin/serviceability/coverage/{id}/deactivate", id)
                        .with(adminJwt(admin)).param("version", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("INACTIVE"));
    }

    @Test
    void staleVersionAndPageErrorsReturn409And400() throws Exception {
        UUID admin = UUID.randomUUID();
        UUID id = UUID.randomUUID();
        when(coverageService.deactivate(eq(id), eq(1L), eq(admin)))
                .thenThrow(new ServiceabilityException(HttpStatus.CONFLICT,
                        ServiceabilityErrorCode.COVERAGE_VERSION_CONFLICT));

        mockMvc.perform(patch("/api/v1/admin/serviceability/coverage/{id}/deactivate", id)
                        .with(adminJwt(admin)).param("version", "1"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(false))
                .andExpect(jsonPath("$.errorCode").value("COVERAGE_VERSION_CONFLICT"));

        when(coverageService.list(any(), any(), any(), any(), eq(0), eq(101)))
                .thenThrow(new ServiceabilityException(HttpStatus.BAD_REQUEST,
                        ServiceabilityErrorCode.COVERAGE_PAGE_INVALID));
        mockMvc.perform(get("/api/v1/admin/serviceability/coverage")
                        .with(adminJwt(admin)).param("size", "101"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("COVERAGE_PAGE_INVALID"));
    }

    private static JwtRequestPostProcessor adminJwt(UUID accountId) {
        return jwt()
                .jwt(b -> b.subject(accountId.toString()).claim("roles", List.of("ADMIN")))
                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

    private static CoverageResponse response(UUID store, CoverageStatus status, long revision) {
        Instant created = Instant.parse("2029-12-01T00:00:00Z");
        UUID actor = UUID.randomUUID();
        return CoverageResponse.builder()
                .id(UUID.randomUUID())
                .countryCode("IN")
                .postalCode("380001")
                .storeId(store)
                .priority(1)
                .status(status)
                .coverageRevision(revision)
                .createdBy(actor)
                .updatedBy(actor)
                .createdAt(created)
                .updatedAt(created)
                .version(0)
                .build();
    }
}
