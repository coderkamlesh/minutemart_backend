package com.minutemart.quickcommerce.fulfillment.internal.service;

import com.minutemart.quickcommerce.fulfillment.internal.dto.PickOperation;
import com.minutemart.quickcommerce.fulfillment.internal.dto.PickSheet.Line;
import com.minutemart.quickcommerce.fulfillment.internal.dto.ScanResult;
import com.minutemart.quickcommerce.fulfillment.internal.entity.PickTask;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PickError;
import com.minutemart.quickcommerce.fulfillment.internal.exception.PickException;
import java.util.List;

final class PickVerification {
    private PickVerification() {}

    static ScanResult record(PickTask task, PickOperation op, Line line, List<Line> lines) {
        if (op.quantity() <= 0 || op.quantity() > line.reservedPacks() - line.scannedPacks()
                || (!op.shortage() && (!line.skuId().equals(op.skuId()) || !line.batchId().equals(op.batchId())
                || !line.binId().equals(op.binId())))) {
            throw new PickException(PickError.PICK_SCAN_CONFLICT);
        }
        long scanned = lines.stream().mapToLong(Line::scannedPacks).sum() + (op.shortage() ? 0 : op.quantity());
        long remaining = lines.stream().mapToLong(Line::reservedPacks).sum() - scanned;
        return new ScanResult(task.getId(), task.recordProgress(op.shortage(), remaining), scanned, remaining);
    }
}
