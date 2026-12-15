package com.minutemart.quickcommerce.warehouse.internal.dto;

import java.util.List;

public record ZonePage(List<ZoneResponse> zones, int page, int size, long totalElements) {
}
