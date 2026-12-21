package com.minutemart.quickcommerce.inventory.internal.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.inventory.internal.enums.DiscrepancyType;
import com.minutemart.quickcommerce.inventory.internal.enums.Resolution;
import com.minutemart.quickcommerce.inventory.internal.exception.TransferException;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TransferBalanceTest {
    @Test
    void anotherDemandCannotTakeReservedPacksAndExpiryNeverRestoresAvailability() {
        var stock = new Stock();
        stock.receive(10, false);
        stock.reserveForTransfer(7);
        assertThatThrownBy(() -> stock.reserveForTransfer(4)).isInstanceOf(IllegalArgumentException.class);
        stock.dispatchReserved(3);
        stock.releaseTransfer(4, true);
        assertThat(stock.getOnHandQuantity()).isEqualTo(7L);
        assertThat(stock.getBlockedQuantity()).isEqualTo(7L);
        assertThat(stock.freePacks()).isEqualTo(0L);
    }

    @Test
    void partialReceiptKeepsOutstandingPacksAndRejectsOverReceipt() {
        var allocation = new StockTransferAllocation(UUID.randomUUID(), UUID.randomUUID(), 100);
        allocation.dispatch();
        assertThatThrownBy(allocation::dispatch).isInstanceOf(TransferException.class);
        var line = new TransferDispatchItem(UUID.randomUUID(), allocation, UUID.randomUUID(), BigDecimal.ONE);
        line.account(90, 5, 0);
        assertThat(line.outstanding()).isEqualTo(5L);
        assertThatThrownBy(() -> line.account(5, 1, 0)).isInstanceOf(TransferException.class);
        assertThatThrownBy(() -> line.account(Long.MAX_VALUE, 1, 1)).isInstanceOf(TransferException.class);
        line.account(0, 0, 5);
        assertThat(line.getReceivedQuantity()).isEqualTo(95L);
        assertThat(line.outstanding()).isEqualTo(0L);
    }

    @Test
    void damagedPacksCannotBecomeReceivableViaShortageResolution() {
        var issue = new TransferDiscrepancy(UUID.randomUUID(), DiscrepancyType.DAMAGED, 2);
        var manager = UUID.randomUUID();
        assertThatThrownBy(() -> issue.resolve(Resolution.REOPEN_TRANSIT, "Retry", manager))
                .isInstanceOf(TransferException.class);
        issue.resolve(Resolution.DISPOSED, "Disposed", manager);
        assertThatThrownBy(() -> issue.resolve(Resolution.DISPOSED, "Again", manager))
                .isInstanceOf(TransferException.class);
    }
}
