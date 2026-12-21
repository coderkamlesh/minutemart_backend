package com.minutemart.quickcommerce.delivery.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.minutemart.quickcommerce.delivery.internal.dto.AssignmentReceipt;
import com.minutemart.quickcommerce.delivery.internal.dto.AssignmentRequest;
import com.minutemart.quickcommerce.delivery.internal.dto.PickupProof;
import com.minutemart.quickcommerce.delivery.internal.dto.PickupRequest;
import com.minutemart.quickcommerce.delivery.internal.entity.DeliveryPartner;
import com.minutemart.quickcommerce.delivery.internal.enums.PartnerStatus;
import com.minutemart.quickcommerce.delivery.internal.exception.PickupException;
import com.minutemart.quickcommerce.delivery.internal.repository.DeliveryPartnerRepository;
import com.minutemart.quickcommerce.delivery.internal.repository.PackageIntakeRepository;
import com.minutemart.quickcommerce.fulfillment.api.PackagePickupApi;
import com.minutemart.quickcommerce.fulfillment.api.PackagePickupApi.Receipt;
import com.minutemart.quickcommerce.fulfillment.api.ReadyPackageApi;
import com.minutemart.quickcommerce.fulfillment.api.ReadyPackageApi.ReadyPackage;
import com.minutemart.quickcommerce.identity.api.PartnerAccountFixture;
import com.minutemart.quickcommerce.store.api.StoreStockApi;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

@SpringBootTest(properties = "spring.datasource.url=jdbc:postgresql://localhost:5432/minutemart_test")
@ActiveProfiles("dev")
class PickupIntegrationTests extends PartnerAccountFixture {
    @Autowired private AssignmentService service;
    @Autowired private DeliveryPartnerRepository partners;
    @Autowired private PackageIntakeRepository intake;
    @Autowired private NamedParameterJdbcTemplate db;
    @MockitoBean(enforceOverride = true) private ReadyPackageApi packages;

    @Autowired private PartnerPickupService pickup;
    @Autowired private PickupConfirmationService confirm;
    @MockitoBean(enforceOverride = true) private PackagePickupApi custody;
    @MockitoSpyBean private StoreStockApi stores;

    private final Set<String> partnerRole = Set.of("DELIVERY_PARTNER");
    private final Set<String> staff = Set.of("STORE_STAFF");
    private final UUID keeper = UUID.randomUUID();
    private AssignmentReceipt assignment;
    private final UUID store = UUID.randomUUID();
    private final UUID actor = UUID.randomUUID();
    private final Set<String> admin = Set.of("ADMIN");
    private final UUID packageId = UUID.randomUUID();
    private DeliveryPartner first;
    private DeliveryPartner second;

    @BeforeEach
    void prepare() {
        first = register(store, createCustomer());
        second = register(store, createCustomer());
        ready(packageId);
        assignment = service.assign(store, packageId, actor, admin,
                new AssignmentRequest(first.getId(), UUID.randomUUID(), null));
        doAnswer(call -> null).when(stores).requireKeeper(store, keeper, staff);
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
        var ids = Map.of("ids", List.of(packageId));
        db.update("""
                DELETE FROM delivery.pickup_proof WHERE assignment_id IN
                    (SELECT assignment_id FROM delivery.assignment_history WHERE package_id IN (:ids))
                """, ids);
        db.update("DELETE FROM delivery.assignment WHERE package_id IN (:ids)", ids);
        db.update("DELETE FROM delivery.assignment_history WHERE package_id IN (:ids)", ids);
        db.update("DELETE FROM delivery.package_intake WHERE package_id IN (:ids)", ids);
        for (var partner : List.of(first, second)) {
            partners.delete(partner);
            removeCustomer(partner.getAccountId());
        }
    }

    @Test
    void onlyCurrentPartnerCanListAndIssueForReadyPackages() {
        assertThat(pickup.list(first.getAccountId(), partnerRole).getFirst().assignmentId())
                .isEqualTo(assignment.assignmentId());
        assertThat(pickup.list(second.getAccountId(), partnerRole)).isEmpty();
        assertThatThrownBy(() -> pickup.list(first.getAccountId(), admin)).isInstanceOf(PickupException.class);
        assertThatThrownBy(() -> pickup.issue(second.getAccountId(), partnerRole, assignment.assignmentId()))
                .isInstanceOf(PickupException.class);
        doReturn(Optional.empty()).when(packages).ready(packageId);
        assertThat(pickup.list(first.getAccountId(), partnerRole)).isEmpty();
        assertThatThrownBy(this::issue).isInstanceOf(PickupException.class);
    }

    @Test
    void rotationRejectsOldProofAndExpiredProofCannotTransfer() {
        var old = issue();
        var current = issue();
        assertThat(current.proof()).isNotEqualTo(old.proof());
        assertThatThrownBy(() -> handOver(request(old))).isInstanceOf(PickupException.class);
        expire();
        assertThatThrownBy(() -> handOver(request(current))).isInstanceOf(PickupException.class);
        verify(custody, never()).transfer(any());
    }

    @Test
    void suspensionPreventsPickupEvenWithValidProofAndRole() {
        var request = request(issue());
        first.changeStatus(PartnerStatus.SUSPENDED, first.getVersion(), actor);
        first = partners.saveAndFlush(first);
        assertThatThrownBy(this::issue).isInstanceOf(PickupException.class);
        assertThatThrownBy(() -> handOver(request)).isInstanceOf(PickupException.class);
        verify(custody, never()).transfer(any());
    }

    @Test
    void reassignmentInvalidatesOldProof() {
        var request = request(issue());
        var replacement = service.assign(store, packageId, actor, admin,
                new AssignmentRequest(second.getId(), UUID.randomUUID(), assignment.version()));
        assertThatThrownBy(this::issue).isInstanceOf(PickupException.class);
        assertThatThrownBy(() -> handOver(request)).isInstanceOf(PickupException.class);
        assertThat(pickup.issue(second.getAccountId(), partnerRole, replacement.assignmentId()).assignmentId())
                .isEqualTo(replacement.assignmentId());
        verify(custody, never()).transfer(any());
    }

    @Test
    void keeperAndPartnerMustBeDifferentAccounts() {
        var request = request(issue());
        doAnswer(call -> null).when(stores).requireKeeper(store, first.getAccountId(), staff);
        assertThatThrownBy(() -> confirm.confirm(store, packageId, first.getAccountId(), staff, request))
                .isInstanceOf(PickupException.class);
        verify(custody, never()).transfer(any());
    }

    @Test
    void onlyCompletedReceiptCanBeRecoveredAfterExpiry() {
        var request = request(issue());
        var saved = Receipt.builder().transferId(request.transferId()).packageId(packageId)
                .assignmentId(assignment.assignmentId()).partnerId(first.getId())
                .handedOverBy(keeper).pickedUpAt(Instant.now()).build();
        doReturn(saved).when(custody).transfer(any());
        assertThat(handOver(request)).isEqualTo(saved);
        expire();
        doReturn(Optional.of(saved)).when(custody).replay(any());
        assertThat(handOver(request)).isEqualTo(saved);
        verify(custody).transfer(any());
    }

    private void expire() {
        db.update("UPDATE delivery.pickup_proof SET expires_at = CURRENT_TIMESTAMP WHERE assignment_id = :id",
                Map.of("id", assignment.assignmentId()));
    }

    private PickupProof issue() {
        return pickup.issue(first.getAccountId(), partnerRole, assignment.assignmentId());
    }

    private PickupRequest request(PickupProof proof) {
        return new PickupRequest(UUID.randomUUID(), proof.assignmentId(), proof.proof(), "PKG");
    }

    private Receipt handOver(PickupRequest request) {
        return confirm.confirm(store, packageId, keeper, staff, request);
    }
}
