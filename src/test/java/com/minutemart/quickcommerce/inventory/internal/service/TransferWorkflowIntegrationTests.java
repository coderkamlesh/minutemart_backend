package com.minutemart.quickcommerce.inventory.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.when;

import com.minutemart.quickcommerce.inventory.api.InventoryAvailabilityApi;
import com.minutemart.quickcommerce.inventory.api.StockReservationApi;
import com.minutemart.quickcommerce.inventory.internal.dto.DispatchRequest;
import com.minutemart.quickcommerce.inventory.internal.dto.PutawayRequest;
import com.minutemart.quickcommerce.inventory.internal.dto.ResolveDiscrepancy;
import com.minutemart.quickcommerce.inventory.internal.dto.StockAudit;
import com.minutemart.quickcommerce.inventory.internal.dto.Suggestion;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferActor;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferReceiptRequest;
import com.minutemart.quickcommerce.inventory.internal.enums.AuditKind;
import com.minutemart.quickcommerce.inventory.internal.enums.Resolution;
import com.minutemart.quickcommerce.inventory.internal.enums.StockLocationType;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferStatus;
import com.minutemart.quickcommerce.inventory.internal.repository.StockRepository;
import com.minutemart.quickcommerce.inventory.internal.repository.StockTransferRepository;
import com.minutemart.quickcommerce.store.api.StoreDemandApi;
import com.minutemart.quickcommerce.store.api.StoreOperationsApi;
import com.minutemart.quickcommerce.store.api.StoreStockApi;
import com.minutemart.quickcommerce.store.api.StoreTransferApi;
import com.minutemart.quickcommerce.store.events.ReplenishmentRequestApprovedEvent;
import com.minutemart.quickcommerce.warehouse.api.WarehouseEligibilityApi;
import com.minutemart.quickcommerce.warehouse.api.WarehouseStockApi;
import com.minutemart.quickcommerce.warehouse.api.WarehouseTransferApi;
import com.minutemart.quickcommerce.warehouse.events.GoodsPutAwayEvent;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class TransferWorkflowIntegrationTests {
    @MockitoBean private StoreTransferApi stores;
    @MockitoBean private StoreStockApi storeBins;
    @Autowired private StorePutawayService placements;
    @Autowired private IncomingStock incoming;
    @MockitoBean private WarehouseStockApi warehouseStock;
    @MockitoBean private StoreDemandApi demand;
    @MockitoSpyBean private StoreOperationsApi operations;
    @Autowired private StockRepository stocks;
    @Autowired private StockAuditService audits;
    @Autowired private SuggestionService suggestions;
    @Autowired private StockReservationApi reservations;
    @Autowired private ReconciliationService reconciliation;
    @MockitoBean private WarehouseTransferApi warehouses;
    @MockitoBean private WarehouseEligibilityApi eligibility;
    @Autowired private TransferCreationService creation;
    @Autowired private TransferDispatchService dispatch;
    @Autowired private TransferReceiptService receiving;
    @Autowired private TransferQuery query;
    @Autowired private StockTransferRepository transfers;
    @Autowired private PutawayStockService putaway;
    @Autowired private InventoryAvailabilityApi availability;

    private final UUID warehouse = UUID.randomUUID();
    private final UUID store = UUID.randomUUID();
    private final UUID sku = UUID.randomUUID();
    private final UUID bin = UUID.randomUUID();
    private final UUID requestId = UUID.randomUUID();
    private final UUID lineId = UUID.randomUUID();
    private final TransferActor actor = new TransferActor(UUID.randomUUID(), Set.of("WAREHOUSE_STAFF", "STORE_STAFF"));

    @Test
    void partialAllocationDispatchAndShortageRecoveryConservePacksOnRetry() {
        when(stores.eligibleStorage(eq(store), any())).thenReturn(Map.of(sku, "DRY"));
        when(eligibility.isActive(warehouse)).thenReturn(true);
        when(warehouses.activeBins(eq(warehouse), any())).thenReturn(Map.of(bin, "DRY"));
        putaway.receive(GoodsPutAwayEvent.builder().putawayItemId(UUID.randomUUID()).warehouseId(warehouse)
                .binId(bin).skuId(sku).sellerId(UUID.randomUUID()).batchNumber("T-1")
                .unitCost(BigDecimal.ONE).currency("INR").packVolumeM3(new BigDecimal("0.01"))
                .quantity(10).performedBy(actor.accountId()).occurredAt(Instant.now()).build());
        var approval = approval(12);
        creation.receive(approval);
        creation.receive(approval);
        var transfer = transfers.findByReplenishmentRequestId(requestId).orElseThrow();
        var id = transfer.getId();
        var draft = query.get(StockLocationType.WAREHOUSE, warehouse, id, actor);
        assertThat(draft.transfer().status()).isEqualTo(TransferStatus.PARTIALLY_ALLOCATED);
        assertThat(draft.items().getFirst().pending()).isEqualTo(2L);
        assertThat(draft.items().getFirst().reserved()).isEqualTo(10L);
        assertThat(availability.warehouse(warehouse, sku).availableQuantity()).isEqualTo(0L);

        var input = new DispatchRequest("dispatch-1", List.of(draft.allocations().getFirst().id()));
        var posted = dispatch.dispatch(warehouse, id, actor, draft.transfer().version(), input);
        var replay = dispatch.dispatch(warehouse, id, actor, draft.transfer().version(), input);
        assertThat(replay.created()).isFalse();
        assertThat(replay.postingId()).isEqualTo(posted.postingId());
        var transit = query.transit(StockLocationType.STORE, store, actor, 0, 20);
        assertThat(transit.lines().getFirst().outstandingQuantity()).isEqualTo(10L);
        assertThat(transit.totalElements()).isEqualTo(1L);
        assertThat(transit.lines().getFirst().dispatchId()).isEqualTo(posted.postingId());
        assertThat(transit.lines().getFirst().dispatchedAt()).isNotNull();
        var next = query.transit(StockLocationType.STORE, store, actor, 1, 1);
        assertThat(next.lines()).isEmpty();
        assertThat(next.totalElements()).isEqualTo(1L);

        var shipmentId = posted.details().shipments().getFirst().id();
        var receipt = new TransferReceiptRequest("delivery-1", List.of(TransferReceiptRequest.Line.builder()
                .dispatchItemId(shipmentId).acceptedQuantity(8).shortageQuantity(2).reason("Missing carton").build()));
        long version = posted.details().transfer().version();
        var first = receiving.receive(store, id, posted.postingId(), actor, version, receipt);
        assertThat(receiving.receive(store, id, posted.postingId(), actor, version, receipt).created()).isFalse();
        assertThat(first.details().transfer().status()).isEqualTo(TransferStatus.DISCREPANCY);
        var issue = first.details().discrepancies().getFirst();
        var reopened = receiving.resolve(store, id, issue.id(), actor, first.details().transfer().version(),
                new ResolveDiscrepancy(Resolution.REOPEN_TRANSIT, "Carton found in truck"));
        assertThat(reopened.items().getFirst().inTransit()).isEqualTo(2L);
        var second = new TransferReceiptRequest("delivery-2", List.of(TransferReceiptRequest.Line.builder()
                .dispatchItemId(shipmentId).acceptedQuantity(2).build()));
        var result = receiving.receive(store, id, posted.postingId(), actor, reopened.transfer().version(), second);
        assertThat(result.details().items().getFirst().accepted()).isEqualTo(10L);
        assertThat(result.details().items().getFirst().pending()).isEqualTo(2L);
        assertThat(result.details().items().getFirst().inTransit()).isEqualTo(0L);
        assertThat(query.transit(StockLocationType.STORE, store, actor, 0, 20).totalElements()).isZero();
        assertThat(availability.store(store, sku).availableQuantity()).isEqualTo(0L);
        creation.receive(approval);
        assertThat(transfer.getVersion()).isEqualTo(result.details().transfer().version());

        assertThat(incoming.calculate(store, List.of()).incoming().get(sku)).isEqualTo(10L);
        var staged = placements.progress(store, id, first.postingId(), actor).getFirst();
        var split = new PutawayRequest("put-1", List.of(
                new PutawayRequest.Line(staged.receiptItemId(), UUID.randomUUID(), 3),
                new PutawayRequest.Line(staged.receiptItemId(), UUID.randomUUID(), 4)));
        var saved = placements.post(store, id, first.postingId(), actor, staged.version(), split);
        assertThat(placements.post(store, id, first.postingId(), actor, staged.version(), split).created()).isFalse();
        assertThat(incoming.calculate(store, List.of()).incoming().get(sku)).isEqualTo(3L);
        assertThat(placements.placements(store, id, saved.postingId(), actor)).hasSize(2);
        assertThat(availability.store(store, sku).availableQuantity()).isEqualTo(7L);
        assertThat(placements.progress(store, id, first.postingId(), actor).getFirst().allocatedQuantity()).isEqualTo(7L);
        doReturn(true).when(operations).canAcceptOrders(store);
        when(storeBins.bins(store, "DRY")).thenReturn(split.lines().stream()
                .map(line -> new StoreStockApi.Bin(line.binId(), "DRY", BigDecimal.ZERO)).toList());
        var order = UUID.randomUUID();
        var command = new StockReservationApi.ReserveStockCommand(order, store, "hold",
                List.of(new StockReservationApi.Line(sku, 7)));
        var hold = reservations.reserve(command);
        assertThat(reservations.reserve(command).id()).isEqualTo(hold.id());
        assertThat(availability.store(store, sku).availableQuantity()).isZero();
        var confirmation = new StockReservationApi.ConfirmReservationCommand(order, hold.id());
        assertThat(reservations.confirm(confirmation).status()).isEqualTo(StockReservationApi.Status.CONFIRMED);
        assertThat(reservations.confirm(confirmation).status()).isEqualTo(StockReservationApi.Status.CONFIRMED);
        assertThat(availability.store(store, sku).availableQuantity()).isZero();
        var cancellation = new StockReservationApi.ReleaseReservationCommand(order, hold.id(), "Cancelled");
        reservations.release(cancellation);
        reservations.release(cancellation);
        assertThat(availability.store(store, sku).availableQuantity()).isEqualTo(7L);
        stocks.flush();
        when(storeBins.occupancy(store)).thenReturn(Map.of(split.lines().getFirst().binId(), new BigDecimal("0.03"),
                split.lines().getLast().binId(), new BigDecimal("0.04")));
        var site = new StockSite(StockLocationType.STORE, store);
        assertThat(reconciliation.scheduled(site).issueCount()).isZero();
        when(storeBins.occupancy(store)).thenReturn(Map.of());
        var run = reconciliation.scheduled(site);
        assertThat(run.issueCount()).isEqualTo(2);
        var reconciliationIssue = reconciliation.issues(site, actor, run.id()).getFirst();
        var repeated = reconciliation.scheduled(site);
        assertThat(reconciliation.issues(site, actor, repeated.id()).getFirst().id()).isEqualTo(reconciliationIssue.id());
    }

    @Test
    void conflictingReplayCannotChangeTheAuthorization() {
        creation.receive(approval(12));
        assertThatThrownBy(() -> creation.receive(approval(11))).isInstanceOf(IllegalStateException.class);
    }


    @Test
    void countApprovalPostsOnlyVarianceAndRequiresIndependentReview() {
        putaway.receive(GoodsPutAwayEvent.builder().putawayItemId(UUID.randomUUID()).warehouseId(warehouse)
                .binId(bin).skuId(sku).sellerId(UUID.randomUUID()).batchNumber("count")
                .unitCost(BigDecimal.ONE).currency("INR").packVolumeM3(new BigDecimal("0.01"))
                .quantity(10).performedBy(actor.accountId()).occurredAt(Instant.now()).build());
        stocks.flush();
        var site = new StockSite(StockLocationType.WAREHOUSE, warehouse);
        var count = audits.count(site, actor, new StockAudit.Count("full", null));
        var started = audits.transition(site, actor, AuditKind.COUNT, count.id(), count.version(), "start", null);
        var balance = audits.detail(site, actor, AuditKind.COUNT, count.id()).items().getFirst();
        var recorded = audits.record(site, actor, count.id(), started.version(),
                new StockAudit.Readings(List.of(new StockAudit.Reading(balance.stockId(), 7L))));
        var submitted = audits.transition(site, actor, AuditKind.COUNT, count.id(), recorded.version(), "submit", null);
        var reviewer = new TransferActor(UUID.randomUUID(), Set.of("WAREHOUSE_MANAGER"));
        audits.transition(site, reviewer, AuditKind.COUNT, count.id(), submitted.version(), "approve", null);
        assertThat(availability.warehouse(warehouse, sku).availableQuantity()).isEqualTo(7L);
        assertThat(audits.detail(site, actor, AuditKind.COUNT, count.id()).adjustments().getFirst().quantityDelta())
                .isEqualTo(-3L);
        assertThat(audits.history(site, actor, AuditKind.COUNT, count.id())).hasSize(5);
    }

    @Test
    void repeatEvaluationKeepsOneSuggestionAndAnUnallocatedApprovalSuppressesIt() {
        var levels = List.of(new StoreDemandApi.Level(sku, 10, 50));
        when(demand.supply(store, 0)).thenReturn(new StoreDemandApi.Supply(warehouse, levels, List.of()));
        suggestions.refresh(store);
        var first = suggestions.list(store, actor, 0).getFirst();
        assertThat(first.suggestedQuantity()).isEqualTo(50);
        suggestions.refresh(store);
        assertThat(suggestions.list(store, actor, 0)).containsExactly(first);
        var approval = new StoreDemandApi.Demand(requestId, lineId, sku, 30L);
        when(demand.supply(store, 0)).thenReturn(new StoreDemandApi.Supply(warehouse, levels, List.of(approval)));
        suggestions.refresh(store);
        assertThat(suggestions.list(store, actor, 0)).isEmpty();
        assertThat(suggestions.get(store, actor, first.id()).status()).isEqualTo("OBSOLETE");
    }

    @Test
    void conversionReplayUsesOriginalDraftEvenAfterMarkerUpdate() {
        var levels = List.of(new StoreDemandApi.Level(sku, 10, 50));
        when(demand.supply(store, 0)).thenReturn(new StoreDemandApi.Supply(warehouse, levels, List.of()));
        when(demand.draft(eq(store), eq(actor.accountId()), eq(actor.roles()), any(),
                eq(List.of(new StoreDemandApi.DraftLine(sku, 50))))).thenReturn(requestId);
        suggestions.refresh(store);
        var row = suggestions.list(store, actor, 0).getFirst();
        var selection = new Suggestion.Conversion(List.of(new Suggestion.Selection(row.id(), row.version())));
        var draft = suggestions.draft(store, actor, selection);
        assertThat(draft).isEqualTo(requestId);
        suggestions.converted(store, selection, draft);
        when(demand.existing(eq(store), any())).thenReturn(java.util.Optional.of(requestId));
        assertThat(suggestions.draft(store, actor, selection)).isEqualTo(requestId);
        assertThat(suggestions.get(store, actor, row.id()).replenishmentRequestId()).isEqualTo(requestId);
    }

    private ReplenishmentRequestApprovedEvent approval(long quantity) {
        var line = ReplenishmentRequestApprovedEvent.Line.builder().requestItemId(lineId).lineNumber(1)
                .skuId(sku).storageType("DRY").requestedQuantity(12).approvedQuantity(quantity).build();
        return ReplenishmentRequestApprovedEvent.builder().requestId(requestId).requestNumber("RR-TEST")
                .requestVersion(2).storeId(store).warehouseId(warehouse).priority("HIGH")
                .reviewedBy(actor.accountId()).reviewedAt(Instant.EPOCH).lines(List.of(line)).build();
    }
}
