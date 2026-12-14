package com.minutemart.quickcommerce.seller.internal.dto;

import java.util.List;

public record ListingPage<T>(List<T> items, int page, int size, long total) {
    public ListingPage {
        items = List.copyOf(items);
    }
}
