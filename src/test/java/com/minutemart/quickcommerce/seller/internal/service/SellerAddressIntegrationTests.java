package com.minutemart.quickcommerce.seller.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minutemart.quickcommerce.seller.internal.dto.SellerAddressDetails;
import com.minutemart.quickcommerce.seller.internal.dto.SellerBusinessDetails;
import com.minutemart.quickcommerce.seller.internal.dto.UpdateSellerAddressRequest;
import com.minutemart.quickcommerce.seller.internal.enums.SellerAddressType;
import com.minutemart.quickcommerce.seller.internal.enums.SellerErrorCode;
import com.minutemart.quickcommerce.seller.internal.enums.SellerType;
import com.minutemart.quickcommerce.seller.internal.exception.SellerException;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class SellerAddressIntegrationTests {
    private static final String PATH = "/api/v1/seller/addresses";

    @Autowired private MockMvc mvc;
    @Autowired private SellerRegistrationService registrations;
    @Autowired private SellerAddressService service;
    @Autowired private SellerRepository sellers;

    private final UUID owner = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();

    @BeforeEach
    void register() {
        var business = SellerBusinessDetails.builder().legalName("Test Supplier").displayName("Test")
                .sellerType(SellerType.WHOLESALER).build();
        registrations.register(owner, business);
        registrations.register(other, business);
    }

    @AfterEach
    void cleanUp() {
        sellers.findByOwnerAccountId(owner).ifPresent(sellers::delete);
        sellers.findByOwnerAccountId(other).ifPresent(sellers::delete);
    }

    @Test
    void billingAloneDoesNotMeetTheSubmissionRequirement() {
        service.create(owner, details(SellerAddressType.BILLING, "Finance"));
        assertThatThrownBy(() -> service.requireRegisteredAddressForSubmission(owner))
                .isInstanceOfSatisfying(SellerException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.SELLER_REGISTERED_ADDRESS_REQUIRED));
        service.create(owner, details(SellerAddressType.REGISTERED, "Head Office"));
        service.requireRegisteredAddressForSubmission(owner);
    }

    @Test
    void billingFollowsRegisteredAddressUnlessAnExplicitBillingAddressExists() {
        var registered = service.create(owner, details(SellerAddressType.REGISTERED, "Head Office"));
        var book = service.list(owner);
        assertThat(book.addresses()).hasSize(1);
        assertThat(book.effectiveBillingAddressId()).isEqualTo(registered.id());
        var billing = service.create(owner, details(SellerAddressType.BILLING, "Finance"));
        assertThat(service.list(owner).effectiveBillingAddressId()).isEqualTo(billing.id());
        assertThatThrownBy(() -> service.create(owner, details(SellerAddressType.BILLING, "Duplicate")))
                .isInstanceOfSatisfying(SellerException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.SELLER_ADDRESS_ALREADY_EXISTS));
        service.delete(owner, billing.id());
        assertThat(service.list(owner).effectiveBillingAddressId()).isEqualTo(registered.id());
        service.delete(owner, registered.id());
        assertThat(service.list(owner).effectiveBillingAddressId()).isNull();
    }

    @Test
    void switchingAndDeletingTheDefaultAffectsOnlyItsOwnType() {
        var first = service.create(owner, details(SellerAddressType.PICKUP, "First"));
        var second = service.create(owner, details(SellerAddressType.PICKUP, "Second"));
        var returns = service.create(owner, details(SellerAddressType.RETURN, "Returns"));
        assertThat(second.isDefault()).isFalse();
        assertThat(service.setDefault(owner, second.id()).isDefault()).isTrue();
        assertThat(service.get(owner, first.id()).isDefault()).isFalse();
        service.delete(owner, second.id());
        assertThat(service.get(owner, first.id()).isDefault()).isTrue();
        assertThat(service.get(owner, returns.id()).isDefault()).isTrue();
        assertThat(service.get(owner, returns.id()).version()).isEqualTo(returns.version());
    }

    @Test
    void anotherSellerCannotReadEditPromoteOrDeleteAnAddress() {
        var address = service.create(owner, details(SellerAddressType.PICKUP, "Office"));
        var request = new UpdateSellerAddressRequest(address.version(), details(SellerAddressType.PICKUP, "Depot"));
        assertThat(service.list(other).addresses()).isEmpty();
        assertNotFound(() -> service.get(other, address.id()));
        assertNotFound(() -> service.update(other, address.id(), request));
        assertNotFound(() -> service.setDefault(other, address.id()));
        assertNotFound(() -> service.delete(other, address.id()));
        var updated = service.update(owner, address.id(), request);
        assertThat(updated.address()).isEqualTo(request.address());
        assertThatThrownBy(() -> service.update(owner, address.id(), request))
                .isInstanceOfSatisfying(SellerException.class,
                        ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.SELLER_ADDRESS_VERSION_CONFLICT));
    }

    @Test
    void concurrentFirstPickupsProduceExactlyOneDefault() throws Exception {
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> {
                start.await();
                return service.create(owner, details(SellerAddressType.PICKUP, "A"));
            });
            var second = pool.submit(() -> {
                start.await();
                return service.create(owner, details(SellerAddressType.PICKUP, "B"));
            });
            start.countDown();
            assertThat(first.get(15, TimeUnit.SECONDS).id()).isNotEqualTo(second.get(15, TimeUnit.SECONDS).id());
        }
        var addresses = service.list(owner).addresses();
        assertThat(addresses).hasSize(2);
        assertThat(addresses.stream().filter(address -> address.isDefault()).count()).isEqualTo(1);
    }

    @Test
    void requiresAuthenticationAndRejectsInvalidIndianPins() throws Exception {
        mvc.perform(get(PATH)).andExpect(status().isUnauthorized());
        String payload = """
                {"addressType":"REGISTERED","addressLine1":"Plot 1","city":"Nashik",
                 "state":"Maharashtra","postalCode":"022001"}
                """;
        var applicant = jwt().jwt(token -> token.subject(owner.toString()));
        mvc.perform(post(PATH).with(applicant).contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isBadRequest());
        mvc.perform(post(PATH).with(applicant).contentType(MediaType.APPLICATION_JSON)
                        .content(payload.replace("022001", "422001")))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andExpect(jsonPath("$.data.isDefault").value(true))
                .andExpect(jsonPath("$.data.address.countryCode").value("IN"));
    }

    private void assertNotFound(Runnable operation) {
        assertThatThrownBy(operation::run).isInstanceOfSatisfying(SellerException.class,
                ex -> assertThat(ex.getCode()).isEqualTo(SellerErrorCode.SELLER_ADDRESS_NOT_FOUND));
    }

    private SellerAddressDetails details(SellerAddressType type, String line) {
        return new SellerAddressDetails(type, line, null, "Nashik", "Maharashtra", "422001", "IN");
    }
}
