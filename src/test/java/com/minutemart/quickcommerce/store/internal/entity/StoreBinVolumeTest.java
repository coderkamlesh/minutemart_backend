package com.minutemart.quickcommerce.store.internal.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.store.internal.dto.BinDetails;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreStatus;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StoreBinVolumeTest {
    @Test
    void splitAllocationCannotExceedCapacityAndCorrectionsCannotFreeTwice() {
        var actor = UUID.randomUUID();
        var bin = new StoreBin(UUID.randomUUID(), "A-01", new BinDetails(BigDecimal.ONE), actor);
        bin.changeStatus(DarkStoreStatus.ACTIVE, actor);
        bin.adjustVolume(new BigDecimal("0.125"), actor);
        bin.adjustVolume(new BigDecimal("0.875"), actor);
        assertThatThrownBy(() -> bin.adjustVolume(new BigDecimal("0.001"), actor))
                .isInstanceOf(DarkStoreException.class);
        assertThatThrownBy(() -> bin.changeStatus(DarkStoreStatus.INACTIVE, actor))
                .isInstanceOf(DarkStoreException.class);
        assertThat(bin.getOccupiedVolumeM3()).isEqualByComparingTo(BigDecimal.ONE);
        bin.adjustVolume(BigDecimal.ONE.negate(), actor);
        assertThatThrownBy(() -> bin.adjustVolume(BigDecimal.ONE.negate(), actor))
                .isInstanceOf(DarkStoreException.class);
        assertThat(bin.getOccupiedVolumeM3()).isEqualByComparingTo(BigDecimal.ZERO);
    }
}
