package com.minutemart.quickcommerce.warehouse.internal.dto;

import java.util.List;

public record ReturnablePage(List<ReturnableBatch> batches, int page, int size, long totalElements) {
}
