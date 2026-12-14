package com.minutemart.quickcommerce.seller.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minutemart.quickcommerce.seller.internal.dto.BankAccountDetails;
import com.minutemart.quickcommerce.seller.internal.dto.RejectBankAccountRequest;
import com.minutemart.quickcommerce.seller.internal.dto.SellerBusinessDetails;
import com.minutemart.quickcommerce.seller.internal.dto.UpdateBankAccountRequest;
import com.minutemart.quickcommerce.seller.internal.enums.BankAccountType;
import com.minutemart.quickcommerce.seller.internal.enums.BankVerificationStatus;
import com.minutemart.quickcommerce.seller.internal.enums.SellerType;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
import com.minutemart.quickcommerce.seller.internal.repository.SellerBankAccountRepository;
import com.minutemart.quickcommerce.seller.internal.repository.SellerRepository;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "spring.datasource.url=jdbc:postgresql://localhost:5432/minutemart_test")
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class SellerBankAccountIntegrationTests {
    private static final String PATH = "/api/v1/seller/bank-account";
    private static final String ADMIN = "/api/v1/admin/sellers/{sellerId}/bank-account";

    @Autowired private MockMvc mvc;
    @Autowired private SellerRegistrationService registrations;
    @Autowired private SellerBankAccountService service;
    @Autowired private SellerBankAccountRepository accounts;
    @Autowired private SellerRepository sellers;

    private final UUID owner = UUID.randomUUID();
    private final UUID admin = UUID.randomUUID();
    private final BankAccountDetails details =
            new BankAccountDetails("Supplier", "001234567890", BankAccountType.CURRENT, "HDFC0001234");
    private UUID sellerId;

    @BeforeEach
    void register() {
        sellerId = registrations.register(owner, SellerBusinessDetails.builder()
                .legalName("Supplier").displayName("Supplier").sellerType(SellerType.DISTRIBUTOR).build()).id();
    }

    @AfterEach
    void cleanup() {
        sellers.findByOwnerAccountId(owner).ifPresent(sellers::delete);
    }

    @Test
    void responsesMaskTheNumberAndReviewRequiresAdmin() throws Exception {
        var applicant = jwt().jwt(t -> t.subject(owner.toString()));
        var reviewer = jwt().jwt(t -> t.subject(admin.toString())).authorities(new SimpleGrantedAuthority("ROLE_ADMIN"));
        mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
        mvc.perform(post(PATH).with(applicant).contentType(MediaType.APPLICATION_JSON).content("""
                {"beneficiaryName":"Supplier","accountNumber":"001234567890",
                 "accountType":"CURRENT","ifscCode":"hdfc0001234"}
                """)).andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, containsString("no-store")))
                .andExpect(jsonPath("$.data.accountNumber").value("XXXXXXXX7890"))
                .andExpect(jsonPath("$.data.ifscCode").value("HDFC0001234"))
                .andExpect(content().string(not(containsString(details.accountNumber()))));
        var stored = accounts.findBySellerId(sellerId).orElseThrow();
        assertThat(stored.getAccountNumberEncrypted()).isNotEqualTo(details.accountNumber());
        mvc.perform(get(PATH).with(jwt().jwt(t -> t.subject(UUID.randomUUID().toString()))))
                .andExpect(status().isNotFound());
        mvc.perform(get(ADMIN, sellerId).with(applicant)).andExpect(status().isForbidden());
        mvc.perform(patch(ADMIN + "/verify", sellerId).with(applicant)).andExpect(status().isForbidden());
        mvc.perform(get(ADMIN, sellerId).with(reviewer)).andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accountNumber").value("XXXXXXXX7890"))
                .andExpect(content().string(not(containsString(stored.getAccountNumberEncrypted()))));
        mvc.perform(patch(ADMIN + "/reject", sellerId).with(reviewer).contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"bankAccountId":"%s","version":0,"reason":"Beneficiary mismatch"}
                                """.formatted(stored.getId())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.verificationStatus").value("REJECTED"));
    }

    @Test
    void staleReviewCannotTargetUpdatedOrRecreatedAccounts() {
        var original = service.create(owner, details);
        assertThatThrownBy(() -> service.create(owner, details)).isInstanceOf(SellerException.class);
        var review = new RejectBankAccountRequest(original.id(), original.version(), "Beneficiary mismatch");
        var rejected = service.reject(sellerId, admin, review);
        var revised = service.update(owner, new UpdateBankAccountRequest(original.id(), rejected.version(), details));
        assertThat(revised.verificationStatus()).isEqualTo(BankVerificationStatus.PENDING);
        assertThat(revised.rejectionReason()).isNull();
        assertThatThrownBy(() -> service.reject(sellerId, admin, review)).isInstanceOf(SellerException.class);
        service.delete(owner, revised.id(), revised.version());
        var replacement = service.create(owner, details);
        assertThat(replacement.id()).isNotEqualTo(original.id());
        assertThatThrownBy(() -> service.reject(sellerId, admin, review)).isInstanceOf(SellerException.class);
    }

    @Test
    void concurrentEditsAllowOnlyOneWriterPerVersion() throws Exception {
        var account = service.create(owner, details);
        var request = new UpdateBankAccountRequest(account.id(), account.version(), details);
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> attemptUpdate(start, request));
            var second = pool.submit(() -> attemptUpdate(start, request));
            start.countDown();
            assertThat(first.get(15, TimeUnit.SECONDS)).isNotEqualTo(second.get(15, TimeUnit.SECONDS));
        }
    }

    private boolean attemptUpdate(CountDownLatch start, UpdateBankAccountRequest request) throws InterruptedException {
        start.await();
        try {
            service.update(owner, request);
            return true;
        } catch (SellerException ex) {
            assertThat(ex.getStatus().value()).isEqualTo(409);
            return false;
        }
    }
}
