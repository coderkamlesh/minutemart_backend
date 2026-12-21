package com.minutemart.quickcommerce.warehouse.internal.dto;

import java.util.List;

public record SupplierReturnDetails(SupplierReturnSummary summary, List<SupplierReturnLine> items,
        List<ReplacementDetails> replacements, List<SupplierReturnChange> creditNotes) {
}
