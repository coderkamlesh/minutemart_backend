package com.minutemart.quickcommerce.fulfillment.internal.entity;

import com.minutemart.quickcommerce.fulfillment.api.PackagePickupApi.Handoff;
import com.minutemart.quickcommerce.fulfillment.api.PackagePickupApi.Receipt;
import com.minutemart.quickcommerce.fulfillment.api.ReadyPackageApi.ReadyPackage;
import com.minutemart.quickcommerce.fulfillment.events.PackageReady;
import com.minutemart.quickcommerce.fulfillment.internal.dto.PackRequest;
import com.minutemart.quickcommerce.fulfillment.internal.dto.PackageReceipt;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PackageCustody;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PickError;
import com.minutemart.quickcommerce.fulfillment.internal.enums.PickStatus;
import com.minutemart.quickcommerce.fulfillment.internal.exception.PickException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "shipment_package", schema = "fulfillment")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ShipmentPackage {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Getter
    private UUID id;
    @Column(name = "task_id", updatable = false)
    private UUID taskId;
    @Getter
    @Column(name = "order_id", updatable = false)
    private UUID orderId;
    @Getter
    @Column(name = "store_id", updatable = false)
    private UUID storeId;
    @Column(name = "operation_id", updatable = false)
    private UUID operationId;
    @Column(name = "package_code", updatable = false)
    private String packageCode;
    @Column(name = "packed_by", updatable = false)
    private UUID packedBy;
    @Column(name = "packed_at", updatable = false)
    private Instant packedAt;
    @Column(name = "total_packs", updatable = false)
    private long totalPacks;
    @Enumerated(EnumType.STRING)
    private PackageCustody custody;
    @Column(name = "transfer_id")
    private UUID transferId;
    @Column(name = "pickup_assignment_id")
    private UUID pickupAssignmentId;
    @Column(name = "pickup_partner_id")
    private UUID pickupPartnerId;
    @Column(name = "handed_over_by")
    private UUID handedOverBy;
    @Column(name = "picked_up_at")
    private Instant pickedUpAt;

    public ShipmentPackage(PickTask task, UUID actor, PackRequest request, long total) {
        var now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        if (task.view(now).status() != PickStatus.REMOVED || total <= 0) {
            throw new PickException(PickError.PACKAGE_NOT_READY);
        }
        var claim = task.claim();
        taskId = task.getId();
        orderId = claim.orderId();
        storeId = claim.storeId();
        operationId = request.operationId();
        packageCode = request.packageCode();
        packedBy = actor;
        packedAt = now;
        totalPacks = total;
        custody = PackageCustody.STORE;
    }

    public PackageReceipt replay(UUID actor, PackRequest request) {
        if (!packedBy.equals(actor) || !operationId.equals(request.operationId())
                || !packageCode.equals(request.packageCode())) {
            throw new PickException(PickError.PACKAGE_CONFLICT);
        }
        // Packing replays return the original sealing receipt, even after pickup.
        return new PackageReceipt(id, packageCode, orderId, totalPacks, PackageCustody.STORE, packedAt);
    }

    public PackageReceipt receipt() {
        return new PackageReceipt(id, packageCode, orderId, totalPacks, custody, packedAt);
    }

    public Optional<Receipt> completedPickup() {
        return transferId == null ? Optional.empty() : Optional.of(pickupReceipt());
    }

    public Optional<Receipt> pickupReplay(Handoff command) {
        if (!packageCode.equals(command.packageCode())) {
            throw new PickException(PickError.PACKAGE_HANDOFF_CONFLICT);
        }
        if (custody == PackageCustody.STORE) {
            return Optional.empty();
        }
        if (!transferId.equals(command.transferId()) || !pickupAssignmentId.equals(command.assignmentId())
                || !pickupPartnerId.equals(command.partnerId()) || !handedOverBy.equals(command.keeperId())) {
            throw new PickException(PickError.PACKAGE_HANDOFF_CONFLICT);
        }
        return Optional.of(pickupReceipt());
    }

    public Receipt handOver(Handoff command, Instant now) {
        var saved = pickupReplay(command);
        if (saved.isPresent()) {
            return saved.get();
        }
        if (!now.isBefore(command.expiresAt())) {
            throw new PickException(PickError.PACKAGE_HANDOFF_CONFLICT);
        }
        transferId = command.transferId();
        pickupAssignmentId = command.assignmentId();
        pickupPartnerId = command.partnerId();
        handedOverBy = command.keeperId();
        pickedUpAt = now.truncatedTo(ChronoUnit.MICROS);
        custody = PackageCustody.PARTNER;
        return pickupReceipt();
    }

    private Receipt pickupReceipt() {
        return Receipt.builder().transferId(transferId).packageId(id).assignmentId(pickupAssignmentId)
                .partnerId(pickupPartnerId).handedOverBy(handedOverBy).pickedUpAt(pickedUpAt).build();
    }

    public PackageCustody custody() {
        return custody;
    }

    public PackageReady readyEvent() {
        return new PackageReady(id, orderId, storeId, totalPacks);
    }

    public ReadyPackage ready() {
        return new ReadyPackage(id, orderId, storeId, totalPacks);
    }
}
