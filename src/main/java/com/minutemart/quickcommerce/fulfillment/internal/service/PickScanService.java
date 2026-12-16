package com.minutemart.quickcommerce.fulfillment.internal.service;

import com.minutemart.quickcommerce.fulfillment.internal.dto.PickOperation;
import com.minutemart.quickcommerce.fulfillment.internal.dto.PickSheet.Line;
import com.minutemart.quickcommerce.fulfillment.internal.dto.PickSheet;
import com.minutemart.quickcommerce.fulfillment.internal.dto.ScanResult;
import com.minutemart.quickcommerce.fulfillment.internal.entity.PickScan;
import com.minutemart.quickcommerce.fulfillment.internal.entity.PickTask;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PickError;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PickStatus;
import com.minutemart.quickcommerce.fulfillment.internal.exception.PickException;
import com.minutemart.quickcommerce.fulfillment.internal.repository.PickProgressQuery;
import com.minutemart.quickcommerce.fulfillment.internal.repository.PickScanRepository;
import com.minutemart.quickcommerce.fulfillment.internal.repository.PickTaskRepository;
import com.minutemart.quickcommerce.inventory.api.PickAllocationApi;
import com.minutemart.quickcommerce.store.api.StoreStockApi;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class PickScanService {
    private final PickTaskRepository tasks;
    private final PickScanRepository scans;
    private final PickProgressQuery progress;
    private final PickAllocationApi inventory;
    private final StoreStockApi stores;
    private final TransactionTemplate transactions;

    PickScanService(PickTaskRepository tasks, PickScanRepository scans, PickProgressQuery progress,
                    PickAllocationApi inventory, StoreStockApi stores, PlatformTransactionManager manager) {
        this.tasks = tasks;
        this.scans = scans;
        this.progress = progress;
        this.inventory = inventory;
        this.stores = stores;
        this.transactions = new TransactionTemplate(manager);
    }

    public PickSheet allocations(UUID store, UUID id, UUID actor, Set<String> roles) {
        return transactions.execute(status -> sheet(locked(store, id, actor, roles)));
    }

    public ScanResult submit(UUID store, UUID id, UUID actor, Set<String> roles, PickOperation op) {
        Optional<ScanResult> result = transactions.execute(status -> {
            var task = locked(store, id, actor, roles);
            var previous = scans.findByTaskIdAndOperationId(id, op.operationId());
            if (previous.isPresent()) {
                return Optional.of(previous.get().replay(actor, op));
            }
            var sheet = sheet(task);
            if (sheet.status() == PickStatus.REVIEW_REQUIRED) {
                return Optional.empty();
            }
            var line = sheet.allocations().stream().filter(row -> row.allocationId().equals(op.allocationId()))
                    .findFirst().orElseThrow(() -> new PickException(PickError.PICK_SCAN_CONFLICT));
            var receipt = PickVerification.record(task, op, line, sheet.allocations());
            scans.save(new PickScan(actor, op, line, receipt));
            return Optional.of(receipt);
        });
        // Return the conflict only after committing the safety stop.
        return result.orElseThrow(() -> new PickException(PickError.PICK_REVIEW_REQUIRED));
    }

    private PickTask locked(UUID store, UUID id, UUID actor, Set<String> roles) {
        stores.requireKeeper(store, actor, roles);
        var task = tasks.findByIdAndStoreId(id, store)
                .orElseThrow(() -> new PickException(PickError.PICK_TASK_NOT_FOUND));
        task.requirePicker(actor);
        return task;
    }

    private PickSheet sheet(PickTask task) {
        task.requireScanAccess();
        var claim = task.claim();
        var allocations = inventory.confirmed(claim.storeId(), claim.orderId(), claim.reservationId());
        var counts = progress.counts(task.getId());
        var lines = allocations.stream().map(a -> new Line(a.allocationId(), a.skuId(), a.batchId(),
                a.batchNumber(), a.binId(), a.expiryDate(), a.reservedPacks(),
                counts.getOrDefault(a.allocationId(), 0L), a.eligible())).toList();
        var now = Instant.now();
        task.checkDeadline(now);
        if (lines.isEmpty() || lines.stream().anyMatch(line -> !line.eligible()
                || line.scannedPacks() > line.reservedPacks())
                || lines.stream().filter(line -> line.scannedPacks() > 0).count() != counts.size()) {
            task.freeze();
        }
        return new PickSheet(task.getId(), task.view(now).status(), lines);
    }
}
