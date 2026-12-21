package com.minutemart.quickcommerce.store.internal.dto;

import java.util.List;

public record ZonePage(List<ZoneResponse> zones, int page, int size, long totalElements) {
}
