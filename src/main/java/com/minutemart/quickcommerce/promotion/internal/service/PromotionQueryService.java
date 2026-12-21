package com.minutemart.quickcommerce.promotion.internal.service;

import com.minutemart.quickcommerce.promotion.api.OfferEvaluation;
import com.minutemart.quickcommerce.promotion.api.PromotionApi;
import com.minutemart.quickcommerce.promotion.api.PromotionLine;
import com.minutemart.quickcommerce.promotion.internal.entity.Promotion;
import com.minutemart.quickcommerce.promotion.internal.enums.PromotionErrorCode;
import com.minutemart.quickcommerce.promotion.internal.enums.PromotionStatus;
import com.minutemart.quickcommerce.promotion.internal.exception.PromotionException;
import com.minutemart.quickcommerce.promotion.internal.repository.PromotionRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PromotionQueryService implements PromotionApi {
    private static final String SUPPORTED_CURRENCY = "INR";

    private final PromotionRepository promotions;

    @Override
    public Map<UUID, OfferEvaluation> evaluate(UUID storeId, List<PromotionLine> lines, Instant asOf) {
        if (storeId == null || asOf == null || lines == null || lines.isEmpty()) {
            return Map.of();
        }
        List<PromotionLine> normalized = validateAndNormalize(lines);
        Set<UUID> skuIds = normalized.stream().map(PromotionLine::skuId)
                .collect(Collectors.toUnmodifiableSet());
        Map<UUID, List<PromotionCandidate>> candidates = promotions
                .findEffective(storeId, skuIds, asOf, PromotionStatus.ENABLED)
                .stream()
                .collect(Collectors.groupingBy(Promotion::getSkuId,
                        Collectors.mapping(PromotionCandidate::from, Collectors.toList())));
        Map<UUID, OfferEvaluation> results = new LinkedHashMap<>();
        for (var line : normalized) {
            results.put(line.skuId(), PromotionEvaluator.evaluate(line,
                    candidates.getOrDefault(line.skuId(), List.of())));
        }
        return Map.copyOf(results);
    }

    private static List<PromotionLine> validateAndNormalize(List<PromotionLine> lines) {
        Set<UUID> seen = new HashSet<>();
        List<PromotionLine> normalized = new ArrayList<>(lines.size());
        for (var line : lines) {
            if (line == null || line.skuId() == null || line.unitPrice() == null || line.quantity() < 1) {
                throw invalid();
            }
            if (!SUPPORTED_CURRENCY.equals(line.currency())) {
                throw new PromotionException(HttpStatus.BAD_REQUEST, PromotionErrorCode.PROMOTION_CURRENCY_MISMATCH);
            }
            BigDecimal price = line.unitPrice();
            if (price.signum() <= 0 || price.scale() > 2 || (long) price.precision() - price.scale() > 10) {
                throw invalid();
            }
            if (!seen.add(line.skuId())) {
                throw invalid();
            }
            normalized.add(new PromotionLine(line.skuId(), price.setScale(2), SUPPORTED_CURRENCY, line.quantity()));
        }
        return normalized;
    }

    private static PromotionException invalid() {
        return new PromotionException(HttpStatus.BAD_REQUEST, PromotionErrorCode.PROMOTION_EVALUATION_INVALID);
    }
}
