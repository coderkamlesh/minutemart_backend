package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.internal.dto.DiscrepancyView;
import com.minutemart.quickcommerce.inventory.internal.dto.TransferProgress;
import com.minutemart.quickcommerce.inventory.internal.enums.TransferStatus;
import java.util.List;

final class TransferState {
    private TransferState() {}

    static TransferStatus status(List<TransferProgress> lines, List<DiscrepancyView> discrepancies) {
        if (discrepancies.stream().anyMatch(row -> row.resolution() == null)) {
            return TransferStatus.DISCREPANCY;
        }
        boolean pending = lines.stream().anyMatch(line -> line.pending() > 0);
        boolean reserved = lines.stream().anyMatch(line -> line.reserved() > 0);
        boolean transit = lines.stream().anyMatch(line -> line.inTransit() > 0);
        boolean received = lines.stream().anyMatch(line ->
                line.accepted() > 0 || line.damaged() > 0 || line.shortage() > 0);
        if (received) {
            if (pending || reserved || transit) {
                return TransferStatus.PARTIALLY_RECEIVED;
            }
            return lines.stream().anyMatch(line -> line.damaged() > 0 || line.shortage() > 0)
                    ? TransferStatus.CLOSED_WITH_LOSS : TransferStatus.RECEIVED;
        }
        if (transit) {
            return TransferStatus.IN_TRANSIT;
        }
        if (!reserved) {
            return TransferStatus.PENDING;
        }
        return pending ? TransferStatus.PARTIALLY_ALLOCATED : TransferStatus.ALLOCATED;
    }
}
