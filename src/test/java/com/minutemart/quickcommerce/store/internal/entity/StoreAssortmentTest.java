package com.minutemart.quickcommerce.store.internal.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.store.internal.dto.StockLevels;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class StoreAssortmentTest {
    private final UUID actor = UUID.randomUUID();
    private final StoreAssortment item = new StoreAssortment(UUID.randomUUID(), UUID.randomUUID(),
            new StockLevels(0L, 1L), actor);

    @Test
    void unlistedSkuCanDisableReorderingButNeedsValidLevelsBeforeRelisting() {
        item.changeListing(false, actor);
        item.updateLevels(new StockLevels(0L, 0L), actor);
        assertThatThrownBy(() -> item.changeListing(true, actor)).isInstanceOf(DarkStoreException.class);
        assertThat(item.isListed()).isFalse();

        item.updateLevels(new StockLevels(20L, 100L), actor);
        item.changeListing(true, actor);
        assertThat(item.isListed()).isTrue();
    }

    @Test
    void rejectedLevelChangeDoesNotPreventRestoringPriorListing() {
        assertThatThrownBy(() -> item.updateLevels(new StockLevels(10L, 10L), actor))
                .isInstanceOf(DarkStoreException.class);
        item.changeListing(false, actor);
        assertThatThrownBy(() -> item.updateLevels(new StockLevels(-1L, 0L), actor))
                .isInstanceOf(DarkStoreException.class);
        item.changeListing(true, actor);
        assertThat(item.isListed()).isTrue();
    }
}
