package com.minutemart.quickcommerce.delivery.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.minutemart.quickcommerce.delivery.internal.dto.AssignmentRequest;
import com.minutemart.quickcommerce.delivery.internal.dto.TripCompleteRequest;
import com.minutemart.quickcommerce.delivery.internal.dto.TripFailureRequest;
import com.minutemart.quickcommerce.delivery.internal.entity.DeliveryPartner;
import com.minutemart.quickcommerce.delivery.internal.entity.DeliveryTrip;
import com.minutemart.quickcommerce.delivery.internal.enums.PartnerStatus;
import com.minutemart.quickcommerce.delivery.internal.enums.TripFailureReason;
import com.minutemart.quickcommerce.delivery.internal.enums.TripStatus;
import com.minutemart.quickcommerce.delivery.internal.exception.TripException;
import com.minutemart.quickcommerce.delivery.internal.repository.DeliveryPartnerRepository;
import com.minutemart.quickcommerce.delivery.internal.repository.PackageIntakeRepository;
import com.minutemart.quickcommerce.fulfillment.api.PackagePickupApi;
import com.minutemart.quickcommerce.fulfillment.api.PackagePickupApi.Receipt;
import com.minutemart.quickcommerce.fulfillment.api.ReadyPackageApi;
import com.minutemart.quickcommerce.fulfillment.api.ReadyPackageApi.ReadyPackage;
import com.minutemart.quickcommerce.identity.api.PartnerAccountFixture;
import com.minutemart.quickcommerce.order.api.OrderDeliveryApi;
import com.minutemart.quickcommerce.order.api.OrderDeliveryApi.Destination;
import java.time.Instant;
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
class TripIntegrationTests extends PartnerAccountFixture {
    @Autowired private AssignmentService assignments;
    @Autowired private DeliveryPartnerRepository partners;
    @Autowired private PackageIntakeRepository intake;
    @Autowired private PartnerTripService trips;
    @Autowired private CustomerTripService customers;
    @Autowired private NamedParameterJdbcTemplate db;
    @MockitoBean(enforceOverride = true) private ReadyPackageApi packages;
    @MockitoBean(enforceOverride = true) private PackagePickupApi custody;
    @MockitoBean(enforceOverride = true) private OrderDeliveryApi orders;

    private final UUID store = UUID.randomUUID();
    private final UUID order = UUID.randomUUID();
    private final UUID customer = UUID.randomUUID();
    private final UUID packageId = UUID.randomUUID();
    private final Set<String> partnerRole = Set.of("DELIVERY_PARTNER");
    private final Set<String> customerRole = Set.of("CUSTOMER");
    private UUID account;
    private UUID assignment;
    private DeliveryPartner partner;
    private Receipt pickup;

    @BeforeEach
    void prepare() {
        var admin = UUID.randomUUID();
        account = createCustomer();
        partner = partners.saveAndFlush(new DeliveryPartner(store, account, admin));
        var row = new ReadyPackage(packageId, order, store, 2);
        intake.insertOnce(row);
        doReturn(Optional.of(row)).when(packages).ready(packageId);
        assignment = assignments.assign(store, packageId, admin, Set.of("ADMIN"),
                new AssignmentRequest(partner.getId(), UUID.randomUUID(), null)).assignmentId();
        pickup = Receipt.builder().packageId(packageId).assignmentId(assignment).partnerId(partner.getId())
                .transferId(UUID.randomUUID()).handedOverBy(UUID.randomUUID())
                .pickedUpAt(Instant.now().minusSeconds(60)).build();
        doReturn(Optional.of(pickup)).when(custody).completed(store, packageId);
        doReturn(true).when(orders).owns(customer, order);
        doReturn(Optional.of(Destination.builder().city("Mumbai").build())).when(orders).destination(order, store);
    }

    @AfterEach
    void cleanUp() {
        var ids = Map.of("id", packageId);
        db.update("DELETE FROM delivery.trip_operation WHERE package_id = :id", ids);
        db.update("DELETE FROM delivery.trip WHERE package_id = :id", ids);
        db.update("DELETE FROM delivery.assignment WHERE package_id = :id", ids);
        db.update("DELETE FROM delivery.assignment_history WHERE package_id = :id", ids);
        db.update("DELETE FROM delivery.package_intake WHERE package_id = :id", ids);
        partners.delete(partner);
        removeCustomer(account);
    }

    @Test
    void destinationOnlyDuringTransitAndExactRequestsReplayAfterDelivery() {
        var before = trips.get(account, partnerRole, assignment);
        assertThat(before.progress().status()).isEqualTo(TripStatus.PICKED_UP);
        assertThat(before.destination()).isNull();
        verify(orders, never()).destination(order, store);
        var operation = UUID.randomUUID();
        var started = trips.start(account, partnerRole, assignment, operation);
        assertThat(trips.get(account, partnerRole, assignment).destination().city()).isEqualTo("Mumbai");
        assertThat(customers.get(customer, customerRole, order).status()).isEqualTo(TripStatus.IN_TRANSIT);
        var request = request();
        var completed = trips.complete(account, partnerRole, assignment, request);
        assertThat(completed.status()).isEqualTo(TripStatus.DELIVERED);
        assertThat(trips.complete(account, partnerRole, assignment, request)).isEqualTo(completed);
        assertThat(trips.start(account, partnerRole, assignment, operation)).isEqualTo(started);
        assertThat(trips.get(account, partnerRole, assignment).destination()).isNull();
        verify(orders).destination(order, store);
        assertThat(customers.get(customer, customerRole, order).deliveredAt()).isEqualTo(completed.occurredAt());
        assertThatThrownBy(this::request).isInstanceOf(TripException.class);
        assertThatThrownBy(() -> trips.complete(account, partnerRole, assignment,
                new TripCompleteRequest(request.operationId(), "changed"))).isInstanceOf(TripException.class);
    }

    @Test
    void assignmentCannotSubstituteForCompletedPickup() {
        doReturn(Optional.empty()).when(custody).completed(store, packageId);
        assertThatThrownBy(this::start).isInstanceOf(TripException.class);
        var other = Receipt.builder().packageId(packageId).assignmentId(UUID.randomUUID())
                .partnerId(partner.getId()).transferId(UUID.randomUUID()).pickedUpAt(Instant.now()).build();
        doReturn(Optional.of(other)).when(custody).completed(store, packageId);
        assertThatThrownBy(this::start).isInstanceOf(TripException.class);
    }

    @Test
    void rejectsForeignAccountsMissingRolesAndSelfProof() {
        start();
        assertThatThrownBy(() -> trips.get(customer, partnerRole, assignment)).isInstanceOf(TripException.class);
        assertThatThrownBy(() -> trips.get(account, customerRole, assignment)).isInstanceOf(TripException.class);
        assertThatThrownBy(() -> customers.get(UUID.randomUUID(), customerRole, order)).isInstanceOf(TripException.class);
        assertThatThrownBy(() -> customers.issue(customer, partnerRole, order)).isInstanceOf(TripException.class);
        doReturn(true).when(orders).owns(account, order);
        assertThatThrownBy(() -> customers.issue(account, customerRole, order)).isInstanceOf(TripException.class);
        verify(orders, never()).destination(order, store);
    }

    @Test
    void staleRoleCannotAccessDestinationOrCompleteAfterSuspension() {
        start();
        var command = request();
        partner.changeStatus(PartnerStatus.SUSPENDED, partner.getVersion(), UUID.randomUUID());
        partner = partners.saveAndFlush(partner);
        assertThatThrownBy(() -> trips.get(account, partnerRole, assignment)).isInstanceOf(TripException.class);
        assertThatThrownBy(() -> trips.complete(account, partnerRole, assignment, command))
                .isInstanceOf(TripException.class);
        assertThat(customers.get(customer, customerRole, order).status()).isEqualTo(TripStatus.IN_TRANSIT);
    }

    @Test
    void outOfOrderAndRotatedProofsCannotComplete() {
        assertThatThrownBy(this::request).isInstanceOf(TripException.class);
        assertThatThrownBy(() -> trips.complete(account, partnerRole, assignment,
                new TripCompleteRequest(UUID.randomUUID(), "early"))).isInstanceOf(TripException.class);
        var op = UUID.randomUUID();
        trips.start(account, partnerRole, assignment, op);
        assertThatThrownBy(this::start).isInstanceOf(TripException.class);
        var old = request();
        var current = request();
        assertThatThrownBy(() -> trips.complete(account, partnerRole, assignment, old)).isInstanceOf(TripException.class);
        assertThatThrownBy(() -> trips.complete(account, partnerRole, assignment,
                new TripCompleteRequest(op, current.proof()))).isInstanceOf(TripException.class);
        assertThat(trips.complete(account, partnerRole, assignment, current).status()).isEqualTo(TripStatus.DELIVERED);
    }

    @Test
    void expiryBoundaryIsExclusive() {
        var start = pickup.pickedUpAt().plusSeconds(1);
        var trip = new DeliveryTrip(order, pickup, start);
        var digest = ProofDigest.hash("sample");
        var expiry = start.plusSeconds(300);
        trip.rotateProof(digest, expiry);
        assertThatThrownBy(() -> trip.complete(digest, expiry)).isInstanceOf(TripException.class);
        assertThat(trip.progress().status()).isEqualTo(TripStatus.IN_TRANSIT);
    }

    @Test
    void competingCompletionsProduceOneReceipt() throws Exception {
        start();
        var command = request();
        var barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> compete(barrier, command));
            var second = pool.submit(() -> compete(barrier,
                    new TripCompleteRequest(UUID.randomUUID(), command.proof())));
            assertThat(first.get(10, TimeUnit.SECONDS)).isNotEqualTo(second.get(10, TimeUnit.SECONDS));
        }
        assertThat(db.queryForObject("""
                SELECT count(*) FROM delivery.trip_operation WHERE package_id = :id AND outcome = 'DELIVERED'
                """, Map.of("id", packageId), Long.class)).isEqualTo(1L);
    }

    @Test
    void retryRequiresFreshProofAndReplaysPreserveOriginalAttempt() {
        var startId = UUID.randomUUID();
        var started = trips.start(account, partnerRole, assignment, startId);
        assertThat(started.attemptNumber()).isEqualTo(1);
        var old = request();
        var failure = failure(TripFailureReason.CUSTOMER_UNAVAILABLE);
        var failed = trips.fail(account, partnerRole, assignment, failure);
        assertThat(failed.status()).isEqualTo(TripStatus.RETRY_PENDING);
        assertThat(failed.reason()).isEqualTo(TripFailureReason.CUSTOMER_UNAVAILABLE);
        assertThat(trips.get(account, partnerRole, assignment).destination()).isNull();
        assertThat(customers.get(customer, customerRole, order).attemptNumber()).isEqualTo(1);
        assertThatThrownBy(this::request).isInstanceOf(TripException.class);
        assertThatThrownBy(() -> trips.complete(account, partnerRole, assignment, old)).isInstanceOf(TripException.class);
        assertThatThrownBy(() -> trips.retry(account, partnerRole, assignment, startId)).isInstanceOf(TripException.class);

        var retryId = UUID.randomUUID();
        var retried = trips.retry(account, partnerRole, assignment, retryId);
        assertThat(retried.attemptNumber()).isEqualTo(2);
        assertThat(retried.status()).isEqualTo(TripStatus.IN_TRANSIT);
        assertThat(trips.get(account, partnerRole, assignment).destination()).isNotNull();
        assertThat(trips.fail(account, partnerRole, assignment, failure)).isEqualTo(failed);
        assertThatThrownBy(() -> trips.fail(account, partnerRole, assignment,
                new TripFailureRequest(failure.operationId(), TripFailureReason.CUSTOMER_REFUSED)))
                .isInstanceOf(TripException.class);
        assertThatThrownBy(() -> trips.complete(account, partnerRole, assignment, old)).isInstanceOf(TripException.class);
        var done = trips.complete(account, partnerRole, assignment, request());
        assertThat(done.status()).isEqualTo(TripStatus.DELIVERED);
        assertThat(done.attemptNumber()).isEqualTo(2);
        assertThat(trips.start(account, partnerRole, assignment, startId)).isEqualTo(started);
        assertThat(trips.retry(account, partnerRole, assignment, retryId)).isEqualTo(retried);
        assertThat(customers.get(customer, customerRole, order).status()).isEqualTo(TripStatus.DELIVERED);
    }

    @Test
    void refusalRoutesDirectlyToOriginalStore() {
        start();
        var refused = failure(TripFailureReason.CUSTOMER_REFUSED);
        var saved = trips.fail(account, partnerRole, assignment, refused);
        assertThat(saved.status()).isEqualTo(TripStatus.RETURN_PENDING);
        assertThat(saved.attemptNumber()).isEqualTo(1);
        assertThat(trips.fail(account, partnerRole, assignment, refused)).isEqualTo(saved);
        assertReturnPending();
    }

    @Test
    void secondFailureExhaustsRetryBudget() {
        start();
        var first = trips.fail(account, partnerRole, assignment, failure(TripFailureReason.ADDRESS_UNREACHABLE));
        assertThat(first.status()).isEqualTo(TripStatus.RETRY_PENDING);
        trips.retry(account, partnerRole, assignment, UUID.randomUUID());
        var last = trips.fail(account, partnerRole, assignment, failure(TripFailureReason.CUSTOMER_UNAVAILABLE));
        assertThat(last.attemptNumber()).isEqualTo(2);
        assertReturnPending();
    }

    private void assertReturnPending() {
        var result = trips.get(account, partnerRole, assignment);
        assertThat(result.returnStoreId()).isEqualTo(store);
        assertThat(result.destination()).isNull();
        assertThat(customers.get(customer, customerRole, order).status()).isEqualTo(TripStatus.RETURN_PENDING);
        assertThatThrownBy(this::request).isInstanceOf(TripException.class);
        assertThatThrownBy(() -> trips.retry(account, partnerRole, assignment, UUID.randomUUID()))
                .isInstanceOf(TripException.class);
        assertThatThrownBy(() -> trips.fail(account, partnerRole, assignment, failure(TripFailureReason.CUSTOMER_REFUSED)))
                .isInstanceOf(TripException.class);
    }

    @Test
    void onlyAssignedActivePartnerCanReportOrRetryAnAttempt() {
        var failure = failure(TripFailureReason.CUSTOMER_UNAVAILABLE);
        assertThatThrownBy(() -> trips.fail(account, partnerRole, assignment, failure)).isInstanceOf(TripException.class);
        start();
        assertThatThrownBy(() -> trips.retry(account, partnerRole, assignment, UUID.randomUUID()))
                .isInstanceOf(TripException.class);
        assertThatThrownBy(() -> trips.fail(customer, partnerRole, assignment, failure)).isInstanceOf(TripException.class);
        assertThatThrownBy(() -> trips.fail(account, customerRole, assignment, failure)).isInstanceOf(TripException.class);
        trips.fail(account, partnerRole, assignment, failure);
        assertThatThrownBy(() -> trips.retry(customer, partnerRole, assignment, UUID.randomUUID()))
                .isInstanceOf(TripException.class);
        partner.changeStatus(PartnerStatus.SUSPENDED, partner.getVersion(), UUID.randomUUID());
        partner = partners.saveAndFlush(partner);
        assertThatThrownBy(() -> trips.retry(account, partnerRole, assignment, UUID.randomUUID()))
                .isInstanceOf(TripException.class);
        assertThat(customers.get(customer, customerRole, order).status()).isEqualTo(TripStatus.RETRY_PENDING);
    }

    @Test
    void concurrentFailureAndCompletionResolveTheAttemptOnce() throws Exception {
        start();
        var command = request();
        var failure = failure(TripFailureReason.ADDRESS_UNREACHABLE);
        var barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var completed = pool.submit(() -> compete(barrier, command));
            var failed = pool.submit(() -> {
                barrier.await(5, TimeUnit.SECONDS);
                try {
                    trips.fail(account, partnerRole, assignment, failure);
                    return true;
                } catch (TripException conflict) {
                    return false;
                }
            });
            boolean delivered = completed.get(10, TimeUnit.SECONDS);
            assertThat(failed.get(10, TimeUnit.SECONDS)).isNotEqualTo(delivered);
            assertThat(customers.get(customer, customerRole, order).status())
                    .isEqualTo(delivered ? TripStatus.DELIVERED : TripStatus.RETRY_PENDING);
        }
        assertThat(db.queryForObject("""
                SELECT count(*) FROM delivery.trip_operation
                WHERE package_id = :id AND action IN ('FAIL', 'COMPLETE')
                """, Map.of("id", packageId), Long.class)).isEqualTo(1L);
    }

    private TripFailureRequest failure(TripFailureReason reason) {
        return new TripFailureRequest(UUID.randomUUID(), reason);
    }

    private boolean compete(CyclicBarrier barrier, TripCompleteRequest command) throws Exception {
        barrier.await(5, TimeUnit.SECONDS);
        try {
            trips.complete(account, partnerRole, assignment, command);
            return true;
        } catch (TripException conflict) {
            return false;
        }
    }

    private void start() {
        trips.start(account, partnerRole, assignment, UUID.randomUUID());
    }

    private TripCompleteRequest request() {
        var proof = customers.issue(customer, customerRole, order);
        return new TripCompleteRequest(UUID.randomUUID(), proof.proof());
    }
}
