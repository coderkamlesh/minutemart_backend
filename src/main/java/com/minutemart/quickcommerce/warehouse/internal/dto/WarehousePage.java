package com.minutemart.quickcommerce.warehouse.internal.dto;

import java.util.List;

public record WarehousePage(List<WarehouseResponse> warehouses, int page, int size, long totalElements) {
}
