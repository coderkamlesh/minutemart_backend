package com.minutemart.quickcommerce.fulfillment.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.minutemart.quickcommerce.fulfillment.api.PackagePickupApi;
import com.minutemart.quickcommerce.fulfillment.api.ReadyPackageApi;
import com.minutemart.quickcommerce.fulfillment.events.PackageReady;
import com.minutemart.quickcommerce.fulfillment.internal.dto.PackRequest;
import com.minutemart.quickcommerce.fulfillment.internal.dto.PickOperation;
import com.minutemart.quickcommerce.fulfillment.internal.dto.ScanRequest;
import com.minutemart.quickcommerce.fulfillment.internal.dto.ShortageRequest;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PackageCustody;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PickStatus;
import com.minutemart.quickcommerce.fulfillment.internal.exception.PickException;
import com.minutemart.quickcommerce.inventory.api.OrderConsumptionApi.Removal;
import com.minutemart.quickcommerce.inventory.api.OrderConsumptionApi.Result;
import com.minutemart.quickcommerce.inventory.api.OrderConsumptionApi;
import com.minutemart.quickcommerce.inventory.api.PickAllocationApi.Allocation;
import com.minutemart.quickcommerce.inventory.api.PickAllocationApi;
import com.minutemart.quickcommerce.order.api.OrderPickApi.ClaimResult;
import com.minutemart.quickcommerce.order.api.OrderPickApi.PickSource;
import com.minutemart.quickcommerce.order.api.OrderPickApi;
import com.minutemart.quickcommerce.order.events.OrderConfirmed;
import com.minutemart.quickcommerce.shared.exception.BusinessException;
import com.minutemart.quickcommerce.store.api.StoreStockApi;
import java.time.Instant;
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
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;

@SpringBootTest
@RecordApplicationEvents
@ActiveProfiles("dev")
class PickTaskIntegrationTests {
    @Autowired private PickTaskIntake intake;
    @Autowired private PickTaskService service;
    @Autowired private PickScanService scans;
    @Autowired private RemovalService removals;
    @Autowired private PackingService packing;
    @Autowired private ReadyPackageApi ready;
    @Autowired private PackagePickupApi pickup;
    @Autowired private ApplicationEvents events;
    @MockitoSpyBean private OrderConsumptionApi consumption;
    @MockitoSpyBean private PickAllocationApi inventory;
    @Autowired private NamedParameterJdbcTemplate db;
    @MockitoSpyBean private OrderPickApi orders;
    @MockitoSpyBean private StoreStockApi stores;
    @MockitoBean(enforceOverride = true) private PickRecovery recovery;

    private final UUID order = UUID.randomUUID();
    private final UUID secondOrder = UUID.randomUUID();
    private final UUID store = UUID.randomUUID();
    private final UUID hold = UUID.randomUUID();
    private final UUID actor = UUID.randomUUID();
    private final UUID other = UUID.randomUUID();
    private final Set<String> roles = Set.of("STORE_STAFF");
    private final OrderConfirmed event = new OrderConfirmed(order, UUID.randomUUID(), store, hold);
    private final PickSource source = new PickSource(order, store, hold, Instant.now().plusSeconds(600));

    private final UUID sku = UUID.randomUUID();
    private final Allocation firstBin = allocation(2);
    private final Allocation secondBin = allocation(1);

    private Allocation allocation(long quantity) {
        return new Allocation(UUID.randomUUID(), sku, UUID.randomUUID(), "lot", UUID.randomUUID(),
                quantity, null, true);
    }

    @BeforeEach
    void setup() {
        doReturn(Optional.of(source)).when(orders).confirmed(order);
        doAnswer(call -> null).when(stores).requireKeeper(store, actor, roles);
        doAnswer(call -> null).when(stores).requireKeeper(store, other, roles);
    }

    @AfterEach
    void cleanup() {
        var ids = Map.of("ids", List.of(order, secondOrder));
        db.update("""
                DELETE FROM fulfillment.shipment_package_item WHERE package_id IN
                    (SELECT id FROM fulfillment.shipment_package WHERE order_id IN (:ids))
                """, ids);
        db.update("DELETE FROM fulfillment.shipment_package WHERE order_id IN (:ids)", ids);
        db.update("""
                DELETE FROM fulfillment.pick_scan WHERE task_id IN
                    (SELECT id FROM fulfillment.pick_task WHERE order_id IN (:ids))
                """, ids);
        db.update("DELETE FROM fulfillment.pick_task WHERE order_id IN (:ids)", ids);
    }

    @Test
    void backfillAndRepeatedEventsConvergeOnOneTask() {
        var cursor = UUID.randomUUID();
        doReturn(List.of(source)).when(orders).confirmedAfter(cursor);
        assertThat(intake.backfill(cursor)).isEqualTo(order);
        intake.receive(event);
        intake.receive(event);
        var tasks = service.list(store, actor, roles, 0);
        assertThat(tasks).hasSize(1);
        assertThat(tasks.getFirst().status()).isEqualTo(PickStatus.READY);
        assertThat(tasks.getFirst().orderId()).isEqualTo(order);
        verify(stores).requireKeeper(store, actor, roles);
    }

    @Test
    void staleOrMismatchedEventsCannotCreateTasks() {
        intake.receive(new OrderConfirmed(order, event.customerId(), store, UUID.randomUUID()));
        doReturn(Optional.empty()).when(orders).confirmed(order);
        intake.receive(event);
        assertThat(service.list(store, actor, roles, 0)).isEmpty();
    }

    @Test
    void wrongStoreAndMissingRoleCannotClaim() {
        UUID task = create();
        var foreign = UUID.randomUUID();
        doAnswer(call -> null).when(stores).requireKeeper(foreign, actor, roles);
        assertThatThrownBy(() -> service.claim(foreign, task, actor, roles))
                .isInstanceOfSatisfying(PickException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
        assertThatThrownBy(() -> service.claim(store, task, actor, Set.of()))
                .isInstanceOfSatisfying(BusinessException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        verify(orders, never()).claimPick(any(), any(), any(), any(), any());
    }

    @Test
    void competingPickersHaveOneWinnerAndReplayIsSafe() throws Exception {
        UUID task = create();
        doReturn(ClaimResult.GRANTED).when(orders).claimPick(order, store, hold, task, actor);
        doReturn(ClaimResult.GRANTED).when(orders).claimPick(order, store, hold, task, other);
        var start = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> attempt(start, task, actor));
            var second = pool.submit(() -> attempt(start, task, other));
            var a = first.get(20, TimeUnit.SECONDS);
            var b = second.get(20, TimeUnit.SECONDS);
            assertThat(a.isPresent()).isNotEqualTo(b.isPresent());
            UUID winner = a.or(() -> b).orElseThrow();
            assertThat(service.claim(store, task, winner, roles).status()).isEqualTo(PickStatus.CLAIMED);
            verify(orders, times(1)).claimPick(order, store, hold, task, winner);
        }
    }

    private Optional<UUID> attempt(CyclicBarrier start, UUID task, UUID account) throws Exception {
        start.await(10, TimeUnit.SECONDS);
        try {
            assertThat(service.claim(store, task, account, roles).status()).isEqualTo(PickStatus.CLAIMED);
            return Optional.of(account);
        } catch (PickException failure) {
            assertThat(failure.getStatus()).isEqualTo(HttpStatus.CONFLICT);
            return Optional.empty();
        }
    }

    @Test
    void lostClaimResponseRetriesWithOriginalTaskAndAccount() {
        UUID task = create();
        doThrow(new IllegalStateException("Response lost")).doReturn(ClaimResult.GRANTED)
                .when(orders).claimPick(order, store, hold, task, actor);
        assertThat(service.claim(store, task, actor, roles).status()).isEqualTo(PickStatus.CLAIMING);
        assertThatThrownBy(() -> service.claim(store, task, other, roles)).isInstanceOf(PickException.class);
        db.update("UPDATE fulfillment.pick_task SET next_attempt_at = CURRENT_TIMESTAMP WHERE id = :id",
                Map.of("id", task));
        service.reconcile(task);
        assertThat(service.list(store, actor, roles, 0).getFirst().status()).isEqualTo(PickStatus.CLAIMED);
        verify(orders, times(2)).claimPick(order, store, hold, task, actor);
    }

    @Test
    void rejectedOrderClaimRequiresReview() {
        UUID task = create();
        doReturn(ClaimResult.REJECTED).when(orders).claimPick(order, store, hold, task, actor);
        assertThatThrownBy(() -> service.claim(store, task, actor, roles)).isInstanceOf(PickException.class);
        assertThat(service.list(store, actor, roles, 0).getFirst().status()).isEqualTo(PickStatus.REVIEW_REQUIRED);
    }

    @Test
    void delayedTaskKeepsOriginalDeadlineAndCannotBeClaimed() {
        doReturn(Optional.of(new PickSource(order, store, hold, Instant.now().minusSeconds(1))))
                .when(orders).confirmed(order);
        UUID task = create();
        assertThatThrownBy(() -> service.claim(store, task, actor, roles)).isInstanceOf(PickException.class);
        assertThat(service.list(store, actor, roles, 0).getFirst().status()).isEqualTo(PickStatus.REVIEW_REQUIRED);
        verify(orders, never()).claimPick(any(), any(), any(), any(), any());
    }

    @Test
    void multiBinScansCountOnceAndReplayOriginalReceiptEvenAfterCompletion() {
        UUID id = claimed();
        var op = scan(firstBin, 2);
        var receipt = scans.submit(store, id, actor, roles, op);
        assertThat(receipt.scannedPacks()).isEqualTo(2L);
        assertThat(receipt.remainingPacks()).isEqualTo(1L);
        assertThat(receipt.status()).isEqualTo(PickStatus.CLAIMED);
        var changed = PickOperation.scan(new ScanRequest(op.operationId(), firstBin.allocationId(),
                sku, firstBin.batchId(), firstBin.binId(), 1));
        assertThatThrownBy(() -> scans.submit(store, id, actor, roles, changed)).isInstanceOf(PickException.class);
        assertThatThrownBy(() -> scans.submit(store, id, actor, roles, scan(firstBin, 1)))
                .isInstanceOf(PickException.class);
        var done = scans.submit(store, id, actor, roles, scan(secondBin, 1));
        assertThat(done.status()).isEqualTo(PickStatus.SCANNED);
        assertThat(done.remainingPacks()).isZero();
        assertThat(scans.submit(store, id, actor, roles, op)).isEqualTo(receipt);
        assertThat(scans.allocations(store, id, actor, roles).allocations().getFirst().scannedPacks()).isEqualTo(2L);
    }

    @Test
    void onlyAssignedKeeperCanInspectOrScanMatchingSkuBatchAndBin() {
        UUID id = claimed();
        assertThatThrownBy(() -> scans.allocations(store, id, other, roles))
                .isInstanceOfSatisfying(PickException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        assertThatThrownBy(() -> scans.submit(store, id, other, roles, scan(firstBin, 1)))
                .isInstanceOfSatisfying(PickException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        var allocation = firstBin.allocationId();
        var batch = firstBin.batchId();
        var bin = firstBin.binId();
        for (var input : List.of(
                new ScanRequest(UUID.randomUUID(), allocation, UUID.randomUUID(), batch, bin, 1),
                new ScanRequest(UUID.randomUUID(), allocation, sku, secondBin.batchId(), bin, 1),
                new ScanRequest(UUID.randomUUID(), allocation, sku, batch, secondBin.binId(), 1),
                new ScanRequest(UUID.randomUUID(), UUID.randomUUID(), sku, batch, bin, 1))) {
            assertThatThrownBy(() -> scans.submit(store, id, actor, roles, PickOperation.scan(input)))
                    .isInstanceOfSatisfying(PickException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        }
        assertThat(scans.allocations(store, id, actor, roles).allocations().getFirst().scannedPacks()).isZero();
    }

    @Test
    void shortageFreezesTaskAndPreservesPreviouslyVerifiedPacks() {
        UUID id = claimed();
        scans.submit(store, id, actor, roles, scan(firstBin, 1));
        var shortage = PickOperation.shortage(new ShortageRequest(UUID.randomUUID(),
                firstBin.allocationId(), 1, "One pack missing"));
        var receipt = scans.submit(store, id, actor, roles, shortage);
        assertThat(receipt.status()).isEqualTo(PickStatus.REVIEW_REQUIRED);
        assertThat(receipt.scannedPacks()).isEqualTo(1L);
        assertThat(receipt.remainingPacks()).isEqualTo(2L);
        assertThat(scans.submit(store, id, actor, roles, shortage)).isEqualTo(receipt);
        assertThatThrownBy(() -> scans.submit(store, id, actor, roles, scan(secondBin, 1)))
                .isInstanceOf(PickException.class);
        assertThat(scans.allocations(store, id, actor, roles).allocations().getFirst().scannedPacks()).isEqualTo(1L);
    }

    @Test
    void newlyIneligibleLotFreezesWholeTaskEvenWhenScanningOtherBin() {
        UUID id = claimed();
        var blocked = new Allocation(firstBin.allocationId(), sku, firstBin.batchId(), "lot", firstBin.binId(),
                2, null, false);
        doReturn(List.of(blocked, secondBin)).when(inventory).confirmed(store, order, hold);
        assertThatThrownBy(() -> scans.submit(store, id, actor, roles, scan(secondBin, 1)))
                .isInstanceOf(PickException.class);
        assertThat(service.list(store, actor, roles, 0).getFirst().status()).isEqualTo(PickStatus.REVIEW_REQUIRED);
    }

    @Test
    void concurrentScansCannotBothTakeLastPack() throws Exception {
        UUID id = claimed();
        var barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> scanLast(id, barrier));
            var second = pool.submit(() -> scanLast(id, barrier));
            assertThat(first.get(20, TimeUnit.SECONDS) + second.get(20, TimeUnit.SECONDS)).isEqualTo(1);
        }
        assertThat(scans.allocations(store, id, actor, roles).allocations().getLast().scannedPacks()).isEqualTo(1L);
    }

    private int scanLast(UUID id, CyclicBarrier barrier) throws Exception {
        barrier.await(10, TimeUnit.SECONDS);
        try {
            scans.submit(store, id, actor, roles, scan(secondBin, 1));
            return 1;
        } catch (PickException conflict) {
            assertThat(conflict.getStatus()).isEqualTo(HttpStatus.CONFLICT);
            return 0;
        }
    }

    private PickOperation scan(Allocation line, long quantity) {
        return PickOperation.scan(new ScanRequest(UUID.randomUUID(), line.allocationId(), line.skuId(),
                line.batchId(), line.binId(), quantity));
    }

    @Test
    void removalRequiresCompleteScansAssignedActorAndStableKey() {
        UUID id = claimed();
        var operation = UUID.randomUUID();
        scans.submit(store, id, actor, roles, scan(firstBin, 2));
        assertThatThrownBy(() -> removals.remove(store, id, actor, roles, operation))
                .isInstanceOf(PickException.class);
        scans.submit(store, id, actor, roles, scan(secondBin, 1));
        assertThatThrownBy(() -> removals.remove(store, id, other, roles, operation))
                .isInstanceOfSatisfying(PickException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        doAnswer(call -> {
            Removal request = call.getArgument(0);
            assertThat(request.operationId()).isEqualTo(operation);
            assertThat(request.packsByAllocation()).isEqualTo(Map.of(firstBin.allocationId(), 2L, secondBin.allocationId(), 1L));
            return Result.CONSUMED;
        }).when(consumption).consume(any());
        var result = removals.remove(store, id, actor, roles, operation);
        assertThat(result.status()).isEqualTo(PickStatus.REMOVED);
        assertThat(removals.remove(store, id, actor, roles, operation)).isEqualTo(result);
        assertThatThrownBy(() -> removals.remove(store, id, actor, roles, UUID.randomUUID()))
                .isInstanceOf(PickException.class);
        assertThatThrownBy(() -> scans.allocations(store, id, actor, roles)).isInstanceOf(PickException.class);
        assertThat(service.list(store, actor, roles, 0).getFirst().status()).isEqualTo(PickStatus.REMOVED);
        verify(consumption, times(1)).consume(any());
    }

    @Test
    void lostPostingResponseRecoversAfterDeadlineWithoutChangingOperation() {
        UUID id = fullyScanned();
        var operation = UUID.randomUUID();
        doThrow(new IllegalStateException("Lost after commit")).doAnswer(call -> {
            Removal request = call.getArgument(0);
            assertThat(request.operationId()).isEqualTo(operation);
            assertThat(request.actorId()).isEqualTo(actor);
            return Result.CONSUMED;
        }).when(consumption).consume(any());
        assertThat(removals.remove(store, id, actor, roles, operation).status()).isEqualTo(PickStatus.POSTING);
        db.update("""
                UPDATE fulfillment.pick_task SET next_attempt_at=CURRENT_TIMESTAMP - INTERVAL '1 minute',
                    deadline=CURRENT_TIMESTAMP - INTERVAL '1 minute' WHERE id=:id
                """, Map.of("id", id));
        removals.reconcile(id);
        assertThat(removals.remove(store, id, actor, roles, operation).status()).isEqualTo(PickStatus.REMOVED);
        verify(consumption, times(2)).consume(any());
    }

    @Test
    void definitivePostingFailureFreezesTask() {
        UUID id = fullyScanned();
        doReturn(Result.REJECTED).when(consumption).consume(any());
        assertThatThrownBy(() -> removals.remove(store, id, actor, roles, UUID.randomUUID()))
                .isInstanceOf(PickException.class);
        assertThat(service.list(store, actor, roles, 0).getFirst().status()).isEqualTo(PickStatus.REVIEW_REQUIRED);
    }

    @Test
    void packingRequiresRemovalAndAssignedKeeper() {
        var task = fullyScanned();
        var request = label();
        assertThatThrownBy(() -> packing.pack(store, task, actor, roles, request))
                .isInstanceOfSatisfying(PickException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.CONFLICT));
        remove(task);
        assertThatThrownBy(() -> packing.pack(store, task, other, roles, request))
                .isInstanceOfSatisfying(PickException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
        assertThat(readyEvents()).isZero();
    }

    @Test
    void packingFreezesMultiBinContentsAndPublishesOnce() {
        var task = claimed();
        scans.submit(store, task, actor, roles, scan(firstBin, 1));
        scans.submit(store, task, actor, roles, scan(firstBin, 1));
        scans.submit(store, task, actor, roles, scan(secondBin, 1));
        remove(task);
        var request = label();
        var result = packing.pack(store, task, actor, roles, request);
        assertThat(result.custody()).isEqualTo(PackageCustody.STORE);
        assertThat(result.totalPacks()).isEqualTo(3L);
        assertThat(packing.pack(store, task, actor, roles, request)).isEqualTo(result);
        assertThat(readyEvents()).isEqualTo(1L);
        var manager = Set.of("STORE_MANAGER");
        doAnswer(call -> null).when(stores).requireRead(store, other, manager);
        var details = packing.details(store, result.packageId(), other, manager);
        verify(stores).requireRead(store, other, manager);
        assertThat(details.receipt()).isEqualTo(result);
        assertThat(details.contents()).hasSize(2);
        assertThat(details.contents().stream().filter(line -> line.allocationId().equals(firstBin.allocationId()))
                .findFirst().orElseThrow().quantity()).isEqualTo(2L);
        assertThat(details.contents().stream().filter(line -> line.binId().equals(secondBin.binId()))
                .findFirst().orElseThrow().quantity()).isEqualTo(1L);
        var changed = new PackRequest(request.operationId(), "different");
        assertThatThrownBy(() -> packing.pack(store, task, actor, roles, changed)).isInstanceOf(PickException.class);
        assertThatThrownBy(() -> packing.pack(store, task, actor, roles, label())).isInstanceOf(PickException.class);
        assertThat(readyEvents()).isEqualTo(1L);
    }

    @Test
    void foreignStoreCannotPackOrInspectPackage() {
        var task = fullyScanned();
        remove(task);
        var foreign = UUID.randomUUID();
        doAnswer(call -> null).when(stores).requireKeeper(foreign, actor, roles);
        doAnswer(call -> null).when(stores).requireRead(foreign, actor, roles);
        assertThatThrownBy(() -> packing.pack(foreign, task, actor, roles, label()))
                .isInstanceOfSatisfying(PickException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
        var result = packing.pack(store, task, actor, roles, label());
        assertThatThrownBy(() -> packing.details(foreign, result.packageId(), actor, roles))
                .isInstanceOfSatisfying(PickException.class, ex -> assertThat(ex.getStatus()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void concurrentIdenticalPackRequestsReturnOnePackage() throws Exception {
        var task = fullyScanned();
        remove(task);
        var request = label();
        var barrier = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return packing.pack(store, task, actor, roles, request);
            });
            var second = pool.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return packing.pack(store, task, actor, roles, request);
            });
            assertThat(first.get(20, TimeUnit.SECONDS)).isEqualTo(second.get(20, TimeUnit.SECONDS));
        }
        assertThat(db.queryForObject("SELECT count(*) FROM fulfillment.shipment_package WHERE task_id=:task",
                Map.of("task", task), Long.class)).isEqualTo(1L);
    }

    @Test
    void packageLabelAndOperationCannotBeReusedForAnotherTask() {
        var first = fullyScanned();
        remove(first);
        var request = label();
        packing.pack(store, first, actor, roles, request);
        var otherHold = UUID.randomUUID();
        var source2 = new PickSource(secondOrder, store, otherHold, Instant.now().plusSeconds(600));
        doReturn(Optional.of(source2)).when(orders).confirmed(secondOrder);
        intake.receive(new OrderConfirmed(secondOrder, event.customerId(), store, otherHold));
        var second = service.list(store, actor, roles, 0).stream()
                .filter(row -> row.orderId().equals(secondOrder)).findFirst().orElseThrow().taskId();
        doReturn(ClaimResult.GRANTED).when(orders).claimPick(secondOrder, store, otherHold, second, actor);
        var line = allocation(1);
        doReturn(List.of(line)).when(inventory).confirmed(store, secondOrder, otherHold);
        service.claim(store, second, actor, roles);
        scans.submit(store, second, actor, roles, scan(line, 1));
        remove(second);
        var reusedCode = new PackRequest(UUID.randomUUID(), request.packageCode());
        var reusedOperation = new PackRequest(request.operationId(), label().packageCode());
        assertThatThrownBy(() -> packing.pack(store, second, actor, roles, reusedCode)).isInstanceOf(PickException.class);
        assertThatThrownBy(() -> packing.pack(store, second, actor, roles, reusedOperation)).isInstanceOf(PickException.class);
        assertThat(packing.pack(store, second, actor, roles, label()).orderId()).isEqualTo(secondOrder);
    }

    @Test
    void pickupRejectsWrongLabelAndExpiredProofWithoutChangingCustody() {
        var task = fullyScanned();
        remove(task);
        var receipt = packing.pack(store, task, actor, roles, label());
        var id = receipt.packageId();
        var wrong = handoff(id, "other", Instant.now().plusSeconds(300));
        var expired = handoff(id, receipt.packageCode(), Instant.EPOCH);
        assertThatThrownBy(() -> pickup.transfer(wrong)).isInstanceOf(PickException.class);
        assertThatThrownBy(() -> pickup.transfer(expired)).isInstanceOf(PickException.class);
        assertThat(ready.ready(id)).isPresent();
    }

    @Test
    void concurrentPickupRetriesReturnOneReceiptAndExcludeFurtherTransfers() throws Exception {
        var task = fullyScanned();
        remove(task);
        var packRequest = label();
        var sealed = packing.pack(store, task, actor, roles, packRequest);
        var id = sealed.packageId();
        var command = handoff(id, sealed.packageCode(), Instant.now().plusSeconds(300));
        assertThat(pickup.completed(store, id)).isEmpty();
        var start = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return pickup.transfer(command);
            });
            var second = pool.submit(() -> {
                start.await(5, TimeUnit.SECONDS);
                return pickup.transfer(command);
            });
            var saved = first.get(10, TimeUnit.SECONDS);
            assertThat(second.get(10, TimeUnit.SECONDS)).isEqualTo(saved);
            assertThat(pickup.replay(command)).contains(saved);
            assertThat(pickup.completed(store, id)).contains(saved);
            assertThat(pickup.completed(UUID.randomUUID(), id)).isEmpty();
            assertThat(saved.transferId()).isEqualTo(command.transferId());
        }
        assertThat(ready.ready(id)).isEmpty();
        assertThat(packing.pack(store, task, actor, roles, packRequest)).isEqualTo(sealed);
        var another = handoff(id, sealed.packageCode(), Instant.now().plusSeconds(300));
        assertThatThrownBy(() -> pickup.transfer(another)).isInstanceOf(PickException.class);
    }

    private PackagePickupApi.Handoff handoff(UUID id, String code, Instant expiry) {
        return PackagePickupApi.Handoff.builder().transferId(UUID.randomUUID()).storeId(store)
                .packageId(id).assignmentId(UUID.randomUUID()).partnerId(UUID.randomUUID())
                .keeperId(actor).packageCode(code).expiresAt(expiry).build();
    }

    @Test
    void readyLookupIncludesSealedPackageAndExcludesCursor() {
        var task = fullyScanned();
        remove(task);
        var receipt = packing.pack(store, task, actor, roles, label());
        var row = ready.ready(receipt.packageId()).orElseThrow();
        assertThat(row.orderId()).isEqualTo(order);
        assertThat(row.storeId()).isEqualTo(store);
        assertThat(row.totalPacks()).isEqualTo(3L);
        var page = ready.readyAfter(null);
        while (!page.isEmpty() && !page.contains(row)) {
            var cursor = page.getLast().packageId();
            page = ready.readyAfter(cursor);
            assertThat(page.stream().anyMatch(item -> item.packageId().equals(cursor))).isFalse();
        }
        assertThat(page).contains(row);
        assertThat(ready.readyAfter(receipt.packageId())).doesNotContain(row);
        assertThat(ready.ready(UUID.randomUUID())).isEmpty();
    }

    private long readyEvents() {
        return events.stream(PackageReady.class).filter(event -> event.orderId().equals(order)).count();
    }

    private PackRequest label() {
        return new PackRequest(UUID.randomUUID(), "PKG-" + UUID.randomUUID());
    }

    private void remove(UUID task) {
        doReturn(Result.CONSUMED).when(consumption).consume(any());
        assertThat(removals.remove(store, task, actor, roles, UUID.randomUUID()).status()).isEqualTo(PickStatus.REMOVED);
    }

    private UUID fullyScanned() {
        UUID id = claimed();
        scans.submit(store, id, actor, roles, scan(firstBin, 2));
        scans.submit(store, id, actor, roles, scan(secondBin, 1));
        return id;
    }

    private UUID claimed() {
        var id = create();
        doReturn(ClaimResult.GRANTED).when(orders).claimPick(order, store, hold, id, actor);
        doReturn(List.of(firstBin, secondBin)).when(inventory).confirmed(store, order, hold);
        assertThat(service.claim(store, id, actor, roles).status()).isEqualTo(PickStatus.CLAIMED);
        return id;
    }

    private UUID create() {
        intake.receive(event);
        return service.list(store, actor, roles, 0).getFirst().taskId();
    }
}
