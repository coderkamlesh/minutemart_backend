package com.minutemart.quickcommerce.fulfillment.internal.entity;

import com.minutemart.quickcommerce.fulfillment.internal.dto.PickClaim;
import com.minutemart.quickcommerce.fulfillment.internal.dto.PickTaskView;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PickError;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PickStatus;
import com.minutemart.quickcommerce.fulfillment.internal.exception.PickException;
import com.minutemart.quickcommerce.inventory.api.OrderConsumptionApi.Removal;
import com.minutemart.quickcommerce.inventory.api.OrderConsumptionApi.Result;
import com.minutemart.quickcommerce.order.api.OrderPickApi.ClaimResult;
import com.minutemart.quickcommerce.order.api.OrderPickApi.PickSource;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "pick_task", schema = "fulfillment")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PickTask {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Getter
    private UUID id;
    @Column(name = "order_id", updatable = false)
    private UUID orderId;
    @Column(name = "store_id", updatable = false)
    private UUID storeId;
    @Column(name = "reservation_id", updatable = false)
    private UUID reservationId;
    @Column(name = "deadline", updatable = false)
    private Instant deadline;
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;
    @Column(name = "assigned_account_id")
    private UUID assignedAccountId;
    @Column(name = "claimed_at")
    private Instant claimedAt;
    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;
    @Enumerated(EnumType.STRING)
    private PickStatus status;

    @Column(name = "removal_operation_id")
    private UUID removalOperationId;
    @Column(name = "removal_role")
    private String removalRole;
    @Column(name = "removed_at")
    private Instant removedAt;

    public PickTask(PickSource source, Instant now) {
        orderId = source.orderId();
        storeId = source.storeId();
        reservationId = source.reservationId();
        deadline = source.deadline();
        createdAt = now;
        status = deadline.isAfter(now) ? PickStatus.READY : PickStatus.REVIEW_REQUIRED;
    }

    public void assign(UUID actor, Instant now) {
        if (assignedAccountId != null && !assignedAccountId.equals(actor)) {
            throw new PickException(PickError.PICK_TASK_CONFLICT);
        }
        checkDeadline(now);
        if (status == PickStatus.READY) {
            status = PickStatus.CLAIMING;
            assignedAccountId = actor;
            nextAttemptAt = now;
        }
    }

    public void checkDeadline(Instant now) {
        if (!postingOrRemoved() && !deadline.isAfter(now)) {
            status = PickStatus.REVIEW_REQUIRED;
            nextAttemptAt = null;
        }
    }

    public void requirePicker(UUID accountId) {
        if (!accountId.equals(assignedAccountId) || claimedAt == null) {
            throw new PickException(PickError.PICK_NOT_ASSIGNED);
        }
    }

    private boolean postingOrRemoved() {
        return status == PickStatus.POSTING || status == PickStatus.REMOVED;
    }

    public void requireScanAccess() {
        if (postingOrRemoved()) {
            throw new PickException(PickError.PICK_TASK_CONFLICT);
        }
    }

    public void startRemoval(UUID operationId, String role, Instant now) {
        if (postingOrRemoved() && removalOperationId.equals(operationId)) {
            return;
        }
        if (status != PickStatus.SCANNED) {
            throw new PickException(PickError.PICK_TASK_CONFLICT);
        }
        checkDeadline(now);
        if (status == PickStatus.REVIEW_REQUIRED) {
            return;
        }
        removalOperationId = operationId;
        removalRole = role;
        status = PickStatus.POSTING;
        nextAttemptAt = now;
    }

    public Optional<Removal> removalDue(Instant now, Map<UUID, Long> packs) {
        if (status != PickStatus.POSTING || nextAttemptAt.isAfter(now)) {
            return Optional.empty();
        }
        nextAttemptAt = now.plusSeconds(30);
        return Optional.of(Removal.builder().orderId(orderId).storeId(storeId).reservationId(reservationId)
                .taskId(id).operationId(removalOperationId).actorId(assignedAccountId).authorizedRole(removalRole)
                .deadline(deadline).packsByAllocation(packs).build());
    }

    public void finishRemoval(UUID operationId, Result result, Instant now) {
        if (status != PickStatus.POSTING || !removalOperationId.equals(operationId)) {
            return;
        }
        if (result == Result.CONSUMED) {
            status = PickStatus.REMOVED;
            removedAt = now;
            nextAttemptAt = null;
        } else {
            freeze();
        }
    }

    public void freeze() {
        status = PickStatus.REVIEW_REQUIRED;
        nextAttemptAt = null;
    }

    public PickStatus recordProgress(boolean shortage, long remaining) {
        if (status != PickStatus.CLAIMED) {
            throw new PickException(PickError.PICK_TASK_CONFLICT);
        }
        if (shortage) {
            freeze();
        } else if (remaining == 0) {
            status = PickStatus.SCANNED;
        }
        return status;
    }

    public PickClaim claim() {
        return new PickClaim(orderId, storeId, reservationId, id, assignedAccountId);
    }

    public boolean retryDue(Instant now) {
        checkDeadline(now);
        if (status != PickStatus.CLAIMING || nextAttemptAt.isAfter(now)) {
            return false;
        }
        nextAttemptAt = now.plusSeconds(30);
        return true;
    }

    public void resolve(PickClaim request, ClaimResult result, Instant now) {
        checkDeadline(now);
        if (status != PickStatus.CLAIMING || !claim().equals(request)) {
            return;
        }
        nextAttemptAt = null;
        if (result == ClaimResult.GRANTED) {
            status = PickStatus.CLAIMED;
            claimedAt = now;
        } else {
            status = PickStatus.REVIEW_REQUIRED;
        }
    }

    public PickTaskView view(Instant now) {
        return new PickTaskView(id, orderId, (postingOrRemoved() || deadline.isAfter(now)) ? status : PickStatus.REVIEW_REQUIRED, deadline);
    }
}
