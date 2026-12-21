package com.minutemart.quickcommerce.store.internal.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentDraft;
import com.minutemart.quickcommerce.store.internal.entity.ReplenishmentRequest;
import com.minutemart.quickcommerce.store.internal.enums.ReplenishmentPriority;
import com.minutemart.quickcommerce.store.internal.enums.ReplenishmentStatus;
import com.minutemart.quickcommerce.store.internal.exception.DarkStoreException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReplenishmentRequestTest {
    private final UUID manager = UUID.randomUUID();
    private final ReplenishmentDraft.Line milk = new ReplenishmentDraft.Line(UUID.randomUUID(), 20);
    private final ReplenishmentDraft.Line rice = new ReplenishmentDraft.Line(UUID.randomUUID(), 8);
    private final ReplenishmentDraft original =
            new ReplenishmentDraft(ReplenishmentPriority.NORMAL, List.of(milk, rice));
    private final ReplenishmentRequest request = new ReplenishmentRequest(UUID.randomUUID(), UUID.randomUUID(),
            "demand-1", ReplenishmentHash.of(original), original.priority(), manager);

    @Test
    void replayUsesOriginalOrderedPayloadEvenAfterRevision() {
        request.revise(ReplenishmentPriority.HIGH, manager);
        request.requireMatchingRequest(ReplenishmentHash.of(original));
        var reordered = new ReplenishmentDraft(original.priority(), List.of(rice, milk));
        var changed = new ReplenishmentDraft(original.priority(),
                List.of(new ReplenishmentDraft.Line(milk.skuId(), 21), rice));
        var revised = new ReplenishmentDraft(ReplenishmentPriority.HIGH, original.lines());
        for (var input : List.of(reordered, changed, revised)) {
            assertThatThrownBy(() -> request.requireMatchingRequest(ReplenishmentHash.of(input)))
                    .isInstanceOf(DarkStoreException.class);
        }
    }

    @Test
    void submittedDemandIsFrozenButCanBeCancelledBeforeReview() {
        request.submit(manager);
        var submitted = request.getSubmittedAt();
        assertThatThrownBy(() -> request.revise(ReplenishmentPriority.URGENT, manager))
                .isInstanceOf(DarkStoreException.class);
        assertThatThrownBy(() -> request.submit(manager)).isInstanceOf(DarkStoreException.class);
        request.cancel(manager);
        assertThat(request.getStatus() == ReplenishmentStatus.CANCELLED).isTrue();
        assertThat(submitted.equals(request.getSubmittedAt())).isTrue();
        assertThatThrownBy(() -> request.submit(manager)).isInstanceOf(DarkStoreException.class);
    }

    @Test
    void cancellingDraftDoesNotInventASubmission() {
        request.cancel(manager);
        assertThat(request.getSubmittedAt() == null).isTrue();
        assertThatThrownBy(() -> request.cancel(manager)).isInstanceOf(DarkStoreException.class);
        assertThatThrownBy(() -> request.revise(ReplenishmentPriority.HIGH, manager))
                .isInstanceOf(DarkStoreException.class);
    }
}
