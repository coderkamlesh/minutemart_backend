package com.minutemart.quickcommerce.inventory.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SuggestionEvaluationTest {
    @Test
    void replenishesAtBoundaryWithoutDoubleOrderingIncomingStock() {
        assertThat(SuggestionEvaluation.quantity(30, 100, 10, 15)).isEqualTo(75);
        assertThat(SuggestionEvaluation.quantity(30, 100, 10, 20)).isEqualTo(70);
        assertThat(SuggestionEvaluation.quantity(30, 100, 10, 21)).isZero();
        assertThat(SuggestionEvaluation.quantity(30, 100, Long.MAX_VALUE, 2)).isZero();
        assertThat(SuggestionEvaluation.quantity(0, 100, 0, 0)).isEqualTo(100);
    }
}
