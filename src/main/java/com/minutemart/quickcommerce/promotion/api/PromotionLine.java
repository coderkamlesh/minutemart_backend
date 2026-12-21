package com.minutemart.quickcommerce.promotion.api;

import java.math.BigDecimal;
import java.util.UUID;

/** One line to evaluate. Unit price is the base pack price in INR supplied by the caller. */
public record PromotionLine(UUID skuId, BigDecimal unitPrice, String currency, int quantity) {
}
