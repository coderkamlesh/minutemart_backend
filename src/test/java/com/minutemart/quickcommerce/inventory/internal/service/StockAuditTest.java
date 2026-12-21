package com.minutemart.quickcommerce.inventory.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.inventory.internal.dto.StockAudit;
import com.minutemart.quickcommerce.inventory.internal.enums.AdjustmentReason;
import com.minutemart.quickcommerce.inventory.internal.enums.MovementType;
import com.minutemart.quickcommerce.inventory.internal.exception.TransferException;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StockAuditTest {
    @Test
    void makerCannotApproveAndTerminalCountsCannotPostAgain() {
        var maker = UUID.randomUUID();
        var submitted = new StockAudit.Header(UUID.randomUUID(), "SUBMITTED", maker, 3);
        assertThatThrownBy(() -> StockAuditService.next(submitted, maker, "approve", null))
                .isInstanceOf(TransferException.class);
        assertThat(StockAuditService.next(submitted, UUID.randomUUID(), "approve", null)).isEqualTo("COMPLETED");
        var complete = new StockAudit.Header(submitted.id(), "COMPLETED", maker, 4);
        assertThatThrownBy(() -> StockAuditService.next(complete, UUID.randomUUID(), "approve", null))
                .isInstanceOf(TransferException.class);
    }

    @Test
    void wasteCannotIncreaseInventory() {
        assertThatThrownBy(() -> AdjustmentReason.WASTAGE.movement(5)).isInstanceOf(IllegalArgumentException.class);
        assertThat(AdjustmentReason.COUNT_VARIANCE.movement(-2)).isEqualTo(MovementType.ADJUSTMENT_OUT);
    }
}
