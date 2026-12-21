package com.minutemart.quickcommerce.promotion.api;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Side-effect-free evaluation of automatic per-line offers against caller-supplied base prices. */
public interface PromotionApi {

    Map<UUID, OfferEvaluation> evaluate(UUID storeId, List<PromotionLine> lines, Instant asOf);
}
