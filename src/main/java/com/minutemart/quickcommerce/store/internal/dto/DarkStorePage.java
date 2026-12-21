package com.minutemart.quickcommerce.store.internal.dto;

import java.util.List;

public record DarkStorePage(List<DarkStoreResponse> stores, int page, int size, long totalElements) {
}
