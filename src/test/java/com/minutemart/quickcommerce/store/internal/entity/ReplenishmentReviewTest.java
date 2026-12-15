package com.minutemart.quickcommerce.store.internal.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.catalog.api.SkuSnapshot;
import com.minutemart.quickcommerce.catalog.api.StorageType;
import com.minutemart.quickcommerce.store.internal.enums.ReplenishmentStatus;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReplenishmentReviewTest {
    private final UUID requestId = UUID.randomUUID();

    @Test
    void mixedAndShortApprovalsArePartialEvenWithoutARejectedLine() {
        var first = item(1);
        var second = item(2);
        first.decide(10, null);
        second.decide(6, "Limited supply");
        assertThat(ReplenishmentRequest.reviewStatus(requestId, List.of(first, second))
                == ReplenishmentStatus.PARTIALLY_APPROVED).isTrue();
        var rejected = item(3);
        rejected.decide(0, "Out of stock");
        assertThat(ReplenishmentRequest.reviewStatus(requestId, List.of(first, rejected))
                == ReplenishmentStatus.PARTIALLY_APPROVED).isTrue();
    }

    @Test
    void allFullAndAllZeroDecisionsHaveDistinctOutcomes() {
        var full = item(1);
        full.decide(10, null);
        assertThat(ReplenishmentRequest.reviewStatus(requestId, List.of(full))
                == ReplenishmentStatus.APPROVED).isTrue();
        var none = item(1);
        none.decide(0, "Unavailable");
        assertThat(ReplenishmentRequest.reviewStatus(requestId, List.of(none))
                == ReplenishmentStatus.REJECTED).isTrue();
        assertThatThrownBy(() -> none.decide(10, null)).isInstanceOf(DarkStoreException.class);
    }

    @Test
    void invalidQuantityOrMissingReasonDoesNotConsumeTheDecision() {
        var line = item(1);
        assertThatThrownBy(() -> line.decide(-1, "Unavailable")).isInstanceOf(DarkStoreException.class);
        assertThatThrownBy(() -> line.decide(11, null)).isInstanceOf(DarkStoreException.class);
        assertThatThrownBy(() -> line.decide(0, "  ")).isInstanceOf(DarkStoreException.class);
        assertThatThrownBy(() -> line.decide(9, null)).isInstanceOf(DarkStoreException.class);
        line.decide(8, "Short supply");
        assertThat(line.getApprovedQuantity() == 8L).isTrue();
    }

    @Test
    void pendingAndForeignLinesCannotFinalizeARequest() {
        var line = item(1);
        assertThatThrownBy(() -> ReplenishmentRequest.reviewStatus(requestId, List.of(line)))
                .isInstanceOf(DarkStoreException.class);
        line.decide(10, null);
        assertThatThrownBy(() -> ReplenishmentRequest.reviewStatus(UUID.randomUUID(), List.of(line)))
                .isInstanceOf(DarkStoreException.class);
    }

    private ReplenishmentRequestItem item(int number) {
        var sku = SkuSnapshot.builder().id(UUID.randomUUID()).skuCode("SKU-" + number)
                .name("Product").storageType(StorageType.AMBIENT).build();
        return new ReplenishmentRequestItem(requestId, number, sku, 10);
    }
}
