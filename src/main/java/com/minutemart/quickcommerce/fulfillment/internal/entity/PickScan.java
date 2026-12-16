package com.minutemart.quickcommerce.fulfillment.internal.entity;

import com.minutemart.quickcommerce.fulfillment.internal.dto.PickOperation;
import com.minutemart.quickcommerce.fulfillment.internal.dto.PickSheet.Line;
import com.minutemart.quickcommerce.fulfillment.internal.dto.ScanResult;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PickError;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PickStatus;
import com.minutemart.quickcommerce.fulfillment.internal.exception.PickException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "pick_scan", schema = "fulfillment")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PickScan {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(name = "task_id", updatable = false)
    private UUID taskId;
    @Column(name = "operation_id", updatable = false)
    private UUID operationId;
    @Column(name = "allocation_id", updatable = false)
    private UUID allocationId;
    @Column(name = "account_id", updatable = false)
    private UUID accountId;
    @Column(name = "sku_id", updatable = false)
    private UUID skuId;
    @Column(name = "batch_id", updatable = false)
    private UUID batchId;
    @Column(name = "bin_id", updatable = false)
    private UUID binId;
    @Column(name = "quantity", updatable = false)
    private long quantity;
    @Column(name = "reason", updatable = false)
    private String reason;
    @Enumerated(EnumType.STRING)
    @Column(updatable = false)
    private PickStatus outcome;
    @Column(name = "scanned_packs", updatable = false)
    private long scannedPacks;
    @Column(name = "remaining_packs", updatable = false)
    private long remainingPacks;
    @Column(name = "recorded_at", updatable = false)
    private Instant recordedAt;

    public PickScan(UUID actor, PickOperation op, Line line, ScanResult result) {
        taskId = result.taskId();
        operationId = op.operationId();
        allocationId = line.allocationId();
        accountId = actor;
        skuId = line.skuId();
        batchId = line.batchId();
        binId = line.binId();
        quantity = op.quantity();
        reason = op.reason();
        outcome = result.status();
        scannedPacks = result.scannedPacks();
        remainingPacks = result.remainingPacks();
        recordedAt = Instant.now();
    }

    public ScanResult replay(UUID actor, PickOperation op) {
        if (!accountId.equals(actor) || !allocationId.equals(op.allocationId()) || quantity != op.quantity()
                || !Objects.equals(reason, op.reason()) || (!op.shortage() && (!skuId.equals(op.skuId())
                || !batchId.equals(op.batchId()) || !binId.equals(op.binId())))) {
            throw new PickException(PickError.PICK_SCAN_CONFLICT);
        }
        return new ScanResult(taskId, outcome, scannedPacks, remainingPacks);
    }
}
