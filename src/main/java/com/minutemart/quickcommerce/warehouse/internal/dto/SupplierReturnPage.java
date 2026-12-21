package com.minutemart.quickcommerce.warehouse.internal.dto;

import java.util.List;

public record SupplierReturnPage(List<SupplierReturnSummary> returns, int page, int size, long totalElements) {
}
