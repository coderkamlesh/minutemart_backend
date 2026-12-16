package com.minutemart.quickcommerce.delivery.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doReturn;

import com.minutemart.quickcommerce.delivery.internal.dto.PartnerStatusRequest;
import com.minutemart.quickcommerce.delivery.internal.enums.PartnerStatus;
import com.minutemart.quickcommerce.delivery.internal.exception.PartnerException;
import com.minutemart.quickcommerce.delivery.internal.repository.DeliveryPartnerRepository;
import com.minutemart.quickcommerce.identity.api.PartnerAccountFixture;
import com.minutemart.quickcommerce.identity.api.RoleName;
import com.minutemart.quickcommerce.store.api.StoreOperationsApi;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@SpringBootTest(properties = "spring.datasource.url=jdbc:postgresql://localhost:5432/minutemart_test")
@ActiveProfiles("dev")
class PartnerAdminIntegrationTests extends PartnerAccountFixture {
    @Autowired private PartnerAdminService service;
    @Autowired private DeliveryPartnerRepository partners;
    @MockitoSpyBean private StoreOperationsApi stores;

    private final UUID store = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private final UUID actor = UUID.randomUUID();
    private final Set<String> admin = Set.of("ADMIN");
    private UUID account;

    @BeforeEach
    void prepare() {
        account = createCustomer();
        doReturn(true).when(stores).exists(store);
        doReturn(true).when(stores).exists(other);
    }

    @AfterEach
    void cleanUp() {
        partners.findByAccountId(account).ifPresent(partners::delete);
        removeCustomer(account);
    }

    @Test
    void nonAdminCannotApproveReadOrSuspend() throws Exception {
        var denied = Set.of("STORE_MANAGER", "DELIVERY_PARTNER");
        assertThatThrownBy(() -> service.approve(store, account, actor, denied))
                .isInstanceOf(PartnerException.class);
        assertThat(partners.findByAccountId(account)).isEmpty();
        var saved = service.approve(store, account, actor, admin);
        assertThatThrownBy(() -> service.list(store, denied, 0, 20)).isInstanceOf(PartnerException.class);
        assertThatThrownBy(() -> service.changeStatus(store, account, actor, denied,
                new PartnerStatusRequest(PartnerStatus.SUSPENDED, saved.version())))
                .isInstanceOf(PartnerException.class);
        assertThat(service.list(store, admin, 0, 20).items().getFirst().status()).isEqualTo(PartnerStatus.ACTIVE);
        awaitRole(true);
    }

    @Test
    void requiresExistingStoreAndActiveAccount() {
        var missingStore = UUID.randomUUID();
        doReturn(false).when(stores).exists(missingStore);
        assertThatThrownBy(() -> service.approve(missingStore, account, actor, admin))
                .isInstanceOf(PartnerException.class);
        assertThatThrownBy(() -> service.approve(store, UUID.randomUUID(), actor, admin))
                .isInstanceOf(PartnerException.class);
        assertThat(service.list(store, admin, 0, 20).total()).isZero();
    }

    @Test
    void suspensionSurvivesApprovalReplayAndStaleUpdates() throws Exception {
        var saved = service.approve(store, account, actor, admin);
        assertThat(service.approve(store, account, actor, admin).id()).isEqualTo(saved.id());
        awaitRole(true);
        var request = new PartnerStatusRequest(PartnerStatus.SUSPENDED, saved.version());
        assertThatThrownBy(() -> service.changeStatus(other, account, actor, admin, request))
                .isInstanceOf(PartnerException.class);
        assertThat(service.list(other, admin, 0, 20).items()).isEmpty();
        var suspended = service.changeStatus(store, account, actor, admin, request);
        assertThat(suspended.version()).isEqualTo(saved.version() + 1);
        assertThat(service.approve(store, account, actor, admin).status()).isEqualTo(PartnerStatus.SUSPENDED);
        assertThatThrownBy(() -> service.changeStatus(store, account, actor, admin,
                new PartnerStatusRequest(PartnerStatus.ACTIVE, saved.version())))
                .isInstanceOf(PartnerException.class);
        awaitRole(false);
        assertThat(hasRole(account, RoleName.CUSTOMER)).isTrue();
        var restored = service.changeStatus(store, account, actor, admin,
                new PartnerStatusRequest(PartnerStatus.ACTIVE, suspended.version()));
        assertThat(restored.status()).isEqualTo(PartnerStatus.ACTIVE);
        awaitRole(true);
    }

    @Test
    void competingStoresCannotApproveTheSameAccount() throws Exception {
        var start = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> attempt(store, start));
            var second = pool.submit(() -> attempt(other, start));
            assertThat(first.get(10, TimeUnit.SECONDS)).isNotEqualTo(second.get(10, TimeUnit.SECONDS));
        }
        assertThat(service.list(store, admin, 0, 20).total() + service.list(other, admin, 0, 20).total())
                .isEqualTo(1L);
        awaitRole(true);
    }

    private boolean attempt(UUID target, CyclicBarrier start) throws Exception {
        start.await(5, TimeUnit.SECONDS);
        try {
            service.approve(target, account, actor, admin);
            return true;
        } catch (PartnerException conflict) {
            return false;
        }
    }

    private void awaitRole(boolean expected) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (hasRole(account, RoleName.DELIVERY_PARTNER) != expected && System.nanoTime() < deadline) {
            Thread.sleep(50);
        }
        assertThat(hasRole(account, RoleName.DELIVERY_PARTNER)).isEqualTo(expected);
    }
}
