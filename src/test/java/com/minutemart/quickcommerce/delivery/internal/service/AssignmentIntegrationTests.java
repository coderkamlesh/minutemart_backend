package com.minutemart.quickcommerce.delivery.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doReturn;

import com.minutemart.quickcommerce.delivery.internal.dto.AssignmentReceipt;
import com.minutemart.quickcommerce.delivery.internal.dto.AssignmentRequest;
import com.minutemart.quickcommerce.delivery.internal.entity.DeliveryPartner;
import com.minutemart.quickcommerce.delivery.internal.enums.PartnerStatus;
import com.minutemart.quickcommerce.delivery.internal.exception.AssignmentException;
import com.minutemart.quickcommerce.delivery.internal.repository.DeliveryPartnerRepository;
import com.minutemart.quickcommerce.delivery.internal.repository.PackageIntakeRepository;
import com.minutemart.quickcommerce.fulfillment.api.ReadyPackageApi;
import com.minutemart.quickcommerce.fulfillment.api.ReadyPackageApi.ReadyPackage;
import com.minutemart.quickcommerce.identity.api.PartnerAccountFixture;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(properties = "spring.datasource.url=jdbc:postgresql://localhost:5432/minutemart_test")
@ActiveProfiles("dev")
class AssignmentIntegrationTests extends PartnerAccountFixture {
    @Autowired private AssignmentService service;
    @Autowired private DeliveryPartnerRepository partners;
    @Autowired private PackageIntakeRepository intake;
    @Autowired private NamedParameterJdbcTemplate db;
    @MockitoBean(enforceOverride = true) private ReadyPackageApi packages;

    private final UUID store = UUID.randomUUID();
    private final UUID actor = UUID.randomUUID();
    private final Set<String> admin = Set.of("ADMIN");
    private final UUID packageId = UUID.randomUUID();
    private final UUID secondId = UUID.randomUUID();
    private DeliveryPartner first;
    private DeliveryPartner second;

    @BeforeEach
    void prepare() {
        first = register(store, createCustomer());
        second = register(store, createCustomer());
        ready(packageId);
        ready(secondId);
    }

    private DeliveryPartner register(UUID storeId, UUID account) {
        return partners.saveAndFlush(new DeliveryPartner(storeId, account, actor));
    }

    private void ready(UUID id) {
        var row = new ReadyPackage(id, UUID.randomUUID(), store, 3);
        intake.insertOnce(row);
        doReturn(Optional.of(row)).when(packages).ready(id);
    }

    @AfterEach
    void cleanUp() {
        var ids = Map.of("ids", List.of(packageId, secondId));
        db.update("DELETE FROM delivery.assignment WHERE package_id IN (:ids)", ids);
        db.update("DELETE FROM delivery.assignment_history WHERE package_id IN (:ids)", ids);
        db.update("DELETE FROM delivery.package_intake WHERE package_id IN (:ids)", ids);
        for (var partner : List.of(first, second)) {
            partners.delete(partner);
            removeCustomer(partner.getAccountId());
        }
    }

    @Test
    void replayAfterReassignmentDoesNotRestoreOldAuthority() {
        var original = request(first, null);
        var initial = assign(original);
        assertThat(initial.version()).isZero();
        var replacement = request(second, initial.version());
        var current = assign(replacement);
        assertThat(current.version()).isEqualTo(1L);
        assertThat(current.assignmentId()).isNotEqualTo(initial.assignmentId());
        assertThat(current.partnerId()).isEqualTo(second.getId());
        assertThat(assign(original)).isEqualTo(initial);
        assertThat(assign(replacement)).isEqualTo(current);
        assertThat(service.current(store, packageId, admin)).isEqualTo(current);
        assertThat(historyCount()).isEqualTo(2L);
    }

    @Test
    void operationsAreBoundToActorPackagePartnerAndExpectedVersion() {
        var original = request(first, null);
        var saved = assign(original);
        assertThatThrownBy(() -> service.assign(store, packageId, UUID.randomUUID(), admin, original))
                .isInstanceOf(AssignmentException.class);
        assertThatThrownBy(() -> service.assign(store, secondId, actor, admin, original))
                .isInstanceOf(AssignmentException.class);
        assertThatThrownBy(() -> assign(new AssignmentRequest(second.getId(), original.operationId(), null)))
                .isInstanceOf(AssignmentException.class);
        assertThatThrownBy(() -> assign(new AssignmentRequest(first.getId(), original.operationId(), 0L)))
                .isInstanceOf(AssignmentException.class);
        assertThat(service.current(store, packageId, admin)).isEqualTo(saved);
        assertThat(service.assign(store, secondId, actor, admin, request(first, null)).partnerId())
                .isEqualTo(first.getId());
    }

    @Test
    void versionsAndPartnerChangeAreRequired() {
        assertThatThrownBy(() -> assign(request(first, 0L))).isInstanceOf(AssignmentException.class);
        var saved = assign(request(first, null));
        assertThatThrownBy(() -> assign(request(second, null))).isInstanceOf(AssignmentException.class);
        assertThatThrownBy(() -> assign(request(first, 0L))).isInstanceOf(AssignmentException.class);
        assertThatThrownBy(() -> assign(request(second, 1L))).isInstanceOf(AssignmentException.class);
        assertThat(service.current(store, packageId, admin)).isEqualTo(saved);
        assertThat(historyCount()).isEqualTo(1L);
    }

    @Test
    void nonAdminAndWrongStoreCannotReadWriteOrReplay() {
        var denied = Set.of("DELIVERY_PARTNER");
        var other = UUID.randomUUID();
        var original = request(first, null);
        assertThatThrownBy(() -> service.assign(store, packageId, actor, denied, original))
                .isInstanceOf(AssignmentException.class);
        assertThatThrownBy(() -> service.current(store, packageId, admin)).isInstanceOf(AssignmentException.class);
        assign(original);
        assertThatThrownBy(() -> service.current(store, packageId, denied)).isInstanceOf(AssignmentException.class);
        assertThatThrownBy(() -> service.current(other, packageId, admin)).isInstanceOf(AssignmentException.class);
        assertThatThrownBy(() -> service.assign(other, packageId, actor, admin, original))
                .isInstanceOf(AssignmentException.class);
        assertThatThrownBy(() -> service.assign(store, packageId, actor, denied, original))
                .isInstanceOf(AssignmentException.class);
    }

    @Test
    void unavailablePackageOrIneligiblePartnerCannotCreateHistory() {
        first.changeStatus(PartnerStatus.SUSPENDED, first.getVersion(), actor);
        first = partners.saveAndFlush(first);
        assertThatThrownBy(() -> assign(request(first, null))).isInstanceOf(AssignmentException.class);
        var foreign = register(UUID.randomUUID(), createCustomer());
        var missing = register(store, UUID.randomUUID());
        try {
            assertThatThrownBy(() -> assign(request(foreign, null))).isInstanceOf(AssignmentException.class);
            assertThatThrownBy(() -> assign(request(missing, null))).isInstanceOf(AssignmentException.class);
        } finally {
            partners.delete(foreign);
            removeCustomer(foreign.getAccountId());
            partners.delete(missing);
        }
        doReturn(Optional.empty()).when(packages).ready(packageId);
        assertThatThrownBy(() -> assign(request(second, null))).isInstanceOf(AssignmentException.class);
        assertThat(historyCount()).isZero();
    }

    @Test
    void simultaneousRetriesReturnOneReceipt() throws Exception {
        var original = request(first, null);
        var start = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return assign(original);
            });
            var b = pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return assign(original);
            });
            assertThat(a.get(10, TimeUnit.SECONDS)).isEqualTo(b.get(10, TimeUnit.SECONDS));
        }
        assertThat(historyCount()).isEqualTo(1L);
    }

    @Test
    void competingReassignmentsCommitOnlyOneNewVersion() throws Exception {
        var saved = assign(request(first, null));
        var start = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> compete(start, request(second, saved.version())));
            var b = pool.submit(() -> compete(start, request(second, saved.version())));
            assertThat(a.get(10, TimeUnit.SECONDS)).isNotEqualTo(b.get(10, TimeUnit.SECONDS));
        }
        assertThat(service.current(store, packageId, admin).version()).isEqualTo(1L);
        assertThat(historyCount()).isEqualTo(2L);
    }

    private boolean compete(CyclicBarrier start, AssignmentRequest request) throws Exception {
        start.await(5, TimeUnit.SECONDS);
        try {
            assign(request);
            return true;
        } catch (AssignmentException conflict) {
            return false;
        }
    }

    private AssignmentRequest request(DeliveryPartner partner, Long version) {
        return new AssignmentRequest(partner.getId(), UUID.randomUUID(), version);
    }

    private AssignmentReceipt assign(AssignmentRequest request) {
        return service.assign(store, packageId, actor, admin, request);
    }

    private long historyCount() {
        return db.queryForObject("SELECT count(*) FROM delivery.assignment_history WHERE package_id = :id",
                Map.of("id", packageId), Long.class);
    }
}
