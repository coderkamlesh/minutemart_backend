package com.minutemart.quickcommerce.catalog.api;

/** One published catalog candidate with the opaque cursor that resumes after it. */
public record SkuCandidate(SkuSnapshot sku, String cursor) {
}
