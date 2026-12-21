package com.minutemart.quickcommerce.store.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.catalog.api.StorageType;
import com.minutemart.quickcommerce.store.events.ReplenishmentRequestApprovedEvent;
import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentDetails;
import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentLine;
import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentSummary;
import com.minutemart.quickcommerce.store.internal.enums.ReplenishmentPriority;
import com.minutemart.quickcommerce.store.internal.enums.ReplenishmentStatus;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReplenishmentHandoverTest {
    private final List<Object> events = new ArrayList<>();
    private final ReplenishmentHandover handover = new ReplenishmentHandover(events::add);

    @Test
    void partialApprovalPreservesOriginalLineIdentityAndReplaysTheSameAuthorization() {
        var positive = line(2, 6L);
        var details = details(ReplenishmentStatus.PARTIALLY_APPROVED, line(1, 0L), positive);
        handover.publish(details);
        handover.publish(details);

        var event = (ReplenishmentRequestApprovedEvent) events.getFirst();
        assertThat(events.equals(List.of(event, event))).isTrue();
        assertThat(event.requestId().equals(details.request().id())).isTrue();
        assertThat(event.warehouseId().equals(details.request().warehouseId())).isTrue();
        assertThat(event.storeId().equals(details.request().storeId())).isTrue();
        assertThat(event.lines().size() == 1).isTrue();
        var saved = event.lines().getFirst();
        assertThat(saved.requestItemId().equals(positive.id())).isTrue();
        assertThat(saved.lineNumber() == 2 && saved.approvedQuantity() == 6).isTrue();
        assertThatThrownBy(() -> event.lines().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void onlyPositiveFinalReviewsPublish() {
        handover.publish(details(ReplenishmentStatus.DRAFT, line(1, null)));
        handover.publish(details(ReplenishmentStatus.SUBMITTED, line(1, null)));
        handover.publish(details(ReplenishmentStatus.CANCELLED, line(1, null)));
        handover.publish(details(ReplenishmentStatus.REJECTED, line(1, 0L)));
        assertThat(events.isEmpty()).isTrue();
        handover.publish(details(ReplenishmentStatus.APPROVED, line(1, 10L), line(2, 10L)));
        assertThat(events.size() == 1).isTrue();
        var event = (ReplenishmentRequestApprovedEvent) events.getFirst();
        assertThat(event.lines().size() == 2).isTrue();
    }

    @Test
    void inconsistentSnapshotsFailBeforeAnyPublication() {
        var partial = ReplenishmentStatus.PARTIALLY_APPROVED;
        for (var invalid : List.of(details(partial, line(1, 0L)), details(partial, line(1, null)),
                details(partial, line(2, 4L)), details(partial, line(1, 11L)),
                details(ReplenishmentStatus.APPROVED, line(1, 4L)))) {
            assertThatThrownBy(() -> handover.publish(invalid)).isInstanceOf(IllegalStateException.class);
        }
        assertThat(events.isEmpty()).isTrue();
    }

    private static ReplenishmentDetails details(ReplenishmentStatus status, ReplenishmentLine... lines) {
        var request = ReplenishmentSummary.builder()
                .id(UUID.randomUUID()).requestNumber("RR-1").version(3)
                .storeId(UUID.randomUUID()).warehouseId(UUID.randomUUID())
                .status(status).priority(ReplenishmentPriority.HIGH)
                .reviewedAt(Instant.parse("2027-01-01T10:00:00Z")).reviewedBy(UUID.randomUUID()).build();
        return new ReplenishmentDetails(request, List.of(lines));
    }

    private static ReplenishmentLine line(int number, Long approved) {
        return ReplenishmentLine.builder()
                .id(UUID.randomUUID()).skuId(UUID.randomUUID()).lineNumber(number)
                .storageType(StorageType.CHILLED).requestedQuantity(10).approvedQuantity(approved).build();
    }
}
