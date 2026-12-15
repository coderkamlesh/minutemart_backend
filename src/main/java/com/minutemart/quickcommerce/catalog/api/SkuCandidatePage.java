package com.minutemart.quickcommerce.catalog.api;

import java.util.List;

/** One bounded page of published catalog candidates. */
public record SkuCandidatePage(List<SkuCandidate> items, boolean hasMore) {

    public SkuCandidatePage {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
