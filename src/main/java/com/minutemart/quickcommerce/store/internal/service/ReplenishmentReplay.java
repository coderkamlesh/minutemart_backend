package com.minutemart.quickcommerce.store.internal.service;

import com.minutemart.quickcommerce.store.internal.dto.ReplenishmentDetails;
import com.minutemart.quickcommerce.store.internal.enums.ReplenishmentStatus;
import com.minutemart.quickcommerce.store.internal.repository.ReplenishmentRequestRepository;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Each historical publication commits independently of the scanner. */
@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class ReplenishmentReplay {
    private static final Set<ReplenishmentStatus> APPROVALS =
            Set.of(ReplenishmentStatus.APPROVED, ReplenishmentStatus.PARTIALLY_APPROVED);

    private final ReplenishmentRequestRepository requests;
    private final ReplenishmentLines lines;
    private final ReplenishmentHandover handover;

    @Transactional(readOnly = true)
    public List<UUID> approvedIdsAfter(UUID cursor) {
        var page = PageRequest.of(0, 100);
        return cursor == null ? requests.firstApprovedIds(APPROVALS, page)
                : requests.approvedIdsAfter(APPROVALS, cursor, page);
    }

    @Transactional
    public void replay(UUID requestId) {
        var request = requests.findById(requestId)
                .filter(row -> APPROVALS.contains(row.getStatus()))
                .orElseThrow(() -> new IllegalStateException("No approved replenishment request: " + requestId));
        handover.publish(ReplenishmentDetails.from(request, lines.load(requestId)));
    }
}
