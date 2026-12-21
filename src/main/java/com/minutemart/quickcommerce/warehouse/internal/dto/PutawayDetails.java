package com.minutemart.quickcommerce.warehouse.internal.dto;

import java.util.List;

public record PutawayDetails(PutawaySummary putaway, List<PutawayLine> items) {
}
