package com.minutemart.quickcommerce.warehouse.internal.dto;

import java.util.List;

public record StaffPage(List<StaffResponse> staff, int page, int size, long totalElements) {
}
