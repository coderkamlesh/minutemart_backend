package com.minutemart.quickcommerce.inventory.internal.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class StockCorrectionTest {
    @Test
    void disposalCannotRemoveHeldPacksAndDoesNotMakeExpiredPacksAvailable() {
        var stock = new Stock();
        stock.receive(9, false);
        stock.reserveForTransfer(3);
        stock.correct(-4, true);
        assertThat(stock.freePacks()).isZero();
        assertThat(stock.getBlockedQuantity()).isEqualTo(2);
        assertThatThrownBy(() -> stock.correct(-3, true)).isInstanceOf(IllegalArgumentException.class);
        assertThat(stock.getOnHandQuantity()).isEqualTo(5);
    }
}
