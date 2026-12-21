package com.minutemart.quickcommerce.search.internal.dto;

import java.time.Instant;
import java.util.List;
import lombok.Builder;

@Builder
public record SearchResponse(
        SearchServiceabilitySummary serviceability,
        String query,
        Instant quoteTime,
        List<SearchItem> items,
        String nextCursor,
        boolean hasMore) {

    public SearchResponse {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
