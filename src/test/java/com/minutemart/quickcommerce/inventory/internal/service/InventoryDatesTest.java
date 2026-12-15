package com.minutemart.quickcommerce.inventory.internal.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class InventoryDatesTest {
    @Test
    void expiryDayIsInclusiveAndUndatedLotsRemainEligible() {
        var day = LocalDate.of(2028, 2, 29);
        assertThat(InventoryDates.expired(day, day)).isFalse();
        assertThat(InventoryDates.expired(day, day.plusDays(1))).isTrue();
        assertThat(InventoryDates.expired(null, day.plusYears(1))).isFalse();
    }
}
