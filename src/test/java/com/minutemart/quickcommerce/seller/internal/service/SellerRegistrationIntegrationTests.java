package com.minutemart.quickcommerce.seller.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minutemart.quickcommerce.seller.internal.dto.SellerBusinessDetails;
import com.minutemart.quickcommerce.seller.internal.dto.UpdateSellerDraftRequest;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.enums.SellerStatus;
import com.minutemart.quickcommerce.seller.internal.enums.SellerType;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.SellerRepository;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class SellerRegistrationIntegrationTests {
    private static final String REGISTRATION = "/api/v1/seller/registration";

    @Autowired private MockMvc mvc;
    @Autowired private SellerRegistrationService service;
    @Autowired private SellerRepository sellers;

    private final UUID owner = UUID.randomUUID();

    @AfterEach
    void cleanUp() {
        sellers.findByOwnerAccountId(owner).ifPresent(sellers::delete);
    }

    @Test
    void onlySessionExchangeIsAnonymousAndRequiresAValidRegistrationToken() throws Exception {
        mvc.perform(get(REGISTRATION)).andExpect(status().isUnauthorized());
        mvc.perform(post(REGISTRATION)).andExpect(status().isUnauthorized());
        mvc.perform(put(REGISTRATION)).andExpect(status().isUnauthorized());
        mvc.perform(post(REGISTRATION + "/session")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"registrationToken":"invalid"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.errorCode").value("INVALID_REGISTRATION_TOKEN"));
    }

    @Test
    void authenticatedApplicantCanResumeAndEditOnlyTheirOwnRegistration() throws Exception {
        var applicant = jwt().jwt(token -> token.subject(owner.toString()));
        mvc.perform(post(REGISTRATION).with(applicant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"legalName":"Test Supplier","displayName":"Test","sellerType":"DISTRIBUTOR"}
                                """))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.version").value(0));
        mvc.perform(get(REGISTRATION).with(jwt().jwt(token -> token.subject(UUID.randomUUID().toString()))))
                .andExpect(status().isNotFound());
        mvc.perform(put(REGISTRATION).with(applicant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"version":0,"business":{
                                  "legalName":"Test Supplier","displayName":"New Name","sellerType":"DISTRIBUTOR"
                                }}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(1));
        mvc.perform(get(REGISTRATION).with(applicant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.business.displayName").value("New Name"));
        mvc.perform(put(REGISTRATION).with(applicant)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"version":1,"business":{"legalName":" "}}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void concurrentRegistrationReturnsOneDraftAndReplaysCannotOverwriteIt() throws Exception {
        var start = new CountDownLatch(1);
        var details = business("Original");
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> {
                start.await();
                return service.register(owner, details);
            });
            var second = pool.submit(() -> {
                start.await();
                return service.register(owner, details);
            });
            start.countDown();
            var draft = first.get(15, TimeUnit.SECONDS);
            assertThat(second.get(15, TimeUnit.SECONDS).id()).isEqualTo(draft.id());
            assertThat(draft.status()).isEqualTo(SellerStatus.DRAFT);
            assertThat(service.register(owner, business("Changed")).business()).isEqualTo(details);
        }
    }

    @Test
    void updatesAreOwnerScopedAndRejectStaleVersions() {
        var draft = service.register(owner, business("Original"));
        var request = new UpdateSellerDraftRequest(draft.version(), business("Revised"));
        UUID stranger = UUID.randomUUID();
        assertThatThrownBy(() -> service.current(stranger)).isInstanceOfSatisfying(SellerException.class,
                ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.SELLER_NOT_FOUND));
        assertThatThrownBy(() -> service.update(stranger, request)).isInstanceOfSatisfying(SellerException.class,
                ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.SELLER_NOT_FOUND));

        var updated = service.update(owner, request);
        assertThat(updated.version()).isGreaterThan(draft.version());
        assertThatThrownBy(() -> service.update(owner, request)).isInstanceOfSatisfying(SellerException.class,
                ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.SELLER_VERSION_CONFLICT));
        assertThat(service.current(owner).business()).isEqualTo(request.business());
    }

    @Test
    void mismatchedTaxIdentifiersDoNotCreateADraft() {
        var business = new SellerBusinessDetails("Test", "Test", SellerType.DISTRIBUTOR,
                "27ABCDE1234F1Z5", "ABCDE1234G", null, null);
        assertThatThrownBy(() -> service.register(owner, business)).isInstanceOfSatisfying(SellerException.class,
                ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.SELLER_TAX_ID_MISMATCH));
        assertThat(sellers.findByOwnerAccountId(owner)).isEmpty();
    }

    private SellerBusinessDetails business(String displayName) {
        return SellerBusinessDetails.builder()
                .legalName("Test Supplier")
                .displayName(displayName)
                .sellerType(SellerType.DISTRIBUTOR)
                .build();
    }
}
