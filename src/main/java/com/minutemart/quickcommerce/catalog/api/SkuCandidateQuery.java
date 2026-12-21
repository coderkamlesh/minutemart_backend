package com.minutemart.quickcommerce.catalog.api;

/**
 * Published-candidate lookup. The keyword matches product name, SKU name or SKU code
 * case-insensitively; a null or blank keyword matches every published SKU. A null cursor
 * starts at the beginning, while a cursor from {@link SkuCandidate#cursor()} resumes after
 * that item. Limit must be between 1 and 100.
 */
public record SkuCandidateQuery(String keyword, String cursor, int limit) {
}
