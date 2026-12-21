package com.minutemart.quickcommerce.warehouse.internal.dto;

import java.util.List;

public record PutawayPage(List<PutawaySummary> putaways, int page, int size, long totalElements) {
}
