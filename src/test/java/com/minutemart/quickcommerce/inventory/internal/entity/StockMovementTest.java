package com.minutemart.quickcommerce.inventory.internal.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.inventory.internal.enums.MovementReferenceType;
import com.minutemart.quickcommerce.inventory.internal.enums.MovementType;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StockMovementTest {
    private final UUID actor = UUID.randomUUID();

    @Test
    void fullTransferPreservesTotalOnHandAndSeparatesDispatchFromReceipt() {
        var warehouseStock = UUID.randomUUID();
        var storeStock = UUID.randomUUID();
        var reference = UUID.randomUUID();
        var putaway = new StockMovement(warehouseStock, MovementType.PUTAWAY, UUID.randomUUID(), 100, actor, Instant.EPOCH);
        var dispatch = new StockMovement(warehouseStock, MovementType.TRANSFER_OUT, reference, 40, actor, Instant.EPOCH);
        var receipt = new StockMovement(storeStock, MovementType.TRANSFER_IN, reference, 40, actor, Instant.EPOCH);

        assertThat(putaway.getReferenceType() == MovementReferenceType.PUTAWAY_ITEM).isTrue();
        assertThat(dispatch.getReferenceType() == MovementReferenceType.TRANSFER_DISPATCH_ITEM).isTrue();
        assertThat(receipt.getReferenceType() == MovementReferenceType.TRANSFER_RECEIPT_ITEM).isTrue();
        assertThat(dispatch.getQuantity() == 40).isTrue();
        long remaining = putaway.onHandDelta() + dispatch.onHandDelta();
        assertThat(remaining == 60).isTrue();
        assertThat(remaining + receipt.onHandDelta() == 100).isTrue();
    }

    @Test
    void neitherZeroNorNegativeQuantitiesCanReverseDirection() {
        for (var type : MovementType.values()) {
            for (long quantity : new long[] {0, -1}) {
                assertThatThrownBy(() -> new StockMovement(UUID.randomUUID(), type, UUID.randomUUID(),
                        quantity, actor, Instant.EPOCH)).isInstanceOf(IllegalArgumentException.class);
            }
        }
    }
}
