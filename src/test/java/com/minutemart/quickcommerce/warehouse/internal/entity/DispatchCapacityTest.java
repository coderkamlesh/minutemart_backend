package com.minutemart.quickcommerce.warehouse.internal.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.warehouse.internal.dto.BinDetails;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DispatchCapacityTest {
    @Test
    void delayedReleaseCannotFreeSpaceOccupiedByALaterPutaway() {
        var actor = UUID.randomUUID();
        var bin = new WarehouseBin(UUID.randomUUID(), "A1", new BinDetails(BigDecimal.TEN), actor);
        bin.occupy(BigDecimal.TEN, actor);
        bin.releaseDispatched(BigDecimal.valueOf(6), actor);
        bin.occupy(BigDecimal.valueOf(3), actor);
        bin.releaseDispatched(BigDecimal.valueOf(2), actor);
        bin.releaseDispatched(BigDecimal.valueOf(6), actor);
        assertThat(bin.getOccupiedVolumeM3()).isEqualTo(BigDecimal.valueOf(7));
        assertThatThrownBy(() -> bin.releaseDispatched(BigDecimal.valueOf(14), actor))
                .isInstanceOf(IllegalStateException.class);
        bin.releaseDispatched(BigDecimal.TEN, actor);
        assertThat(bin.getOccupiedVolumeM3()).isEqualTo(BigDecimal.valueOf(3));
    }
}
