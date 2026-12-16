package com.minutemart.quickcommerce.fulfillment.internal.entity;

import com.minutemart.quickcommerce.fulfillment.api.PackageReturnApi.Handoff;
import com.minutemart.quickcommerce.fulfillment.api.PackageReturnApi.Receipt;
import com.minutemart.quickcommerce.fulfillment.internal.dto.ReturnInspectionReceipt;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PackageCustody;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PickError;
import com.minutemart.quickcommerce.fulfillment.internal.enums.ReturnStatus;
import com.minutemart.quickcommerce.fulfillment.internal.exception.PickException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "package_return", schema = "fulfillment")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PackageReturn {
    @Id
    @Column(name = "package_id")
    private UUID packageId;
    @Column(name = "order_id", updatable = false)
    private UUID orderId;
    @Column(name = "store_id", updatable = false)
    private UUID storeId;
    @Column(name = "operation_id", updatable = false)
    private UUID operationId;
    @Column(name = "assignment_id", updatable = false)
    private UUID assignmentId;
    @Column(name = "partner_id", updatable = false)
    private UUID partnerId;
    @Column(name = "received_by", updatable = false)
    private UUID receivedBy;
    @Column(name = "received_at", updatable = false)
    private Instant receivedAt;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ReturnStatus status;
    @Column(name = "inspection_operation_id")
    private UUID inspectionOperationId;
    @Column(name = "inspected_by")
    private UUID inspectedBy;
    @Column(name = "inspected_at")
    private Instant inspectedAt;
    @Version
    private Long version;

    public PackageReturn(ShipmentPackage shipment, Handoff command, Instant now) {
        if (shipment.custody() != PackageCustody.PARTNER) {
            throw new PickException(PickError.PACKAGE_HANDOFF_CONFLICT);
        }
        packageId = shipment.getId();
        orderId = shipment.getOrderId();
        storeId = shipment.getStoreId();
        operationId = command.operationId();
        assignmentId = command.assignmentId();
        partnerId = command.partnerId();
        receivedBy = command.keeperId();
        receivedAt = now;
        status = ReturnStatus.RECEIVED;
    }

    public Receipt replay(Handoff command) {
        if (!operationId.equals(command.operationId()) || !assignmentId.equals(command.assignmentId())
                || !partnerId.equals(command.partnerId()) || !receivedBy.equals(command.keeperId())) {
            throw new PickException(PickError.PACKAGE_HANDOFF_CONFLICT);
        }
        return receipt();
    }

    public Receipt receipt() {
        return Receipt.builder().packageId(packageId).orderId(orderId).storeId(storeId)
                .operationId(operationId).assignmentId(assignmentId).partnerId(partnerId)
                .receivedBy(receivedBy).receivedAt(receivedAt).build();
    }

    public boolean inspected() {
        return status == ReturnStatus.INSPECTED;
    }

    public boolean inspectionMatches(UUID operation) {
        return inspected() && inspectionOperationId.equals(operation);
    }

    public void inspect(UUID operation, UUID actor, Instant now) {
        if (status != ReturnStatus.RECEIVED) {
            throw new PickException(PickError.PACKAGE_RETURN_CONFLICT);
        }
        inspectionOperationId = operation;
        inspectedBy = actor;
        inspectedAt = now;
        status = ReturnStatus.INSPECTED;
    }

    public ReturnInspectionReceipt inspectionReceipt(List<ReturnInspectionReceipt.Line> lines) {
        return new ReturnInspectionReceipt(packageId, orderId, status, inspectionOperationId,
                inspectedBy, inspectedAt, lines);
    }
}
