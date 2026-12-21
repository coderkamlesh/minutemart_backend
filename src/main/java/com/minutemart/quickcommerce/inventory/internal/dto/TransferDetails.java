package com.minutemart.quickcommerce.inventory.internal.dto;

import java.util.List;
import lombok.Builder;

@Builder
public record TransferDetails(TransferSummary transfer, List<TransferProgress> items, List<AllocationView> allocations,
        List<DispatchView> dispatches, List<ShipmentLine> shipments, List<ReceiptView> receipts,
        List<ReceiptLine> receiptLines, List<DiscrepancyView> discrepancies) {}
