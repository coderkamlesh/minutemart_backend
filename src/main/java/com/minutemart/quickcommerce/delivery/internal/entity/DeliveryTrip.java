package com.minutemart.quickcommerce.delivery.internal.entity;

import com.minutemart.quickcommerce.delivery.internal.dto.TripProgress;
import com.minutemart.quickcommerce.delivery.internal.enums.TripErrorCode;
import com.minutemart.quickcommerce.delivery.internal.enums.TripFailureReason;
import com.minutemart.quickcommerce.delivery.internal.enums.TripStatus;
import com.minutemart.quickcommerce.delivery.internal.exception.TripException;
import com.minutemart.quickcommerce.fulfillment.api.PackagePickupApi.Receipt;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpStatus;

@Entity
@Table(name = "trip", schema = "delivery")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DeliveryTrip {
    @Id
    @Column(name = "package_id")
    private UUID packageId;
    @Column(name = "order_id", updatable = false)
    private UUID orderId;
    @Column(name = "assignment_id", updatable = false)
    private UUID assignmentId;
    @Column(name = "transfer_id", updatable = false)
    private UUID transferId;
    @Column(name = "picked_up_at", updatable = false)
    private Instant pickedUpAt;
    @Column(name = "started_at", updatable = false)
    private Instant startedAt;
    @Column(name = "delivered_at")
    private Instant deliveredAt;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private TripStatus status;
    @Column(name = "attempt_number", nullable = false)
    private int attemptNumber;
    @Column(name = "proof_hash")
    private byte[] proofHash;
    @Column(name = "proof_expires_at")
    private Instant proofExpiresAt;
    @Version
    private Long version;

    public DeliveryTrip(UUID orderId, Receipt pickup, Instant now) {
        if (now.isBefore(pickup.pickedUpAt())) {
            throw conflict();
        }
        this.orderId = orderId;
        packageId = pickup.packageId();
        assignmentId = pickup.assignmentId();
        transferId = pickup.transferId();
        pickedUpAt = pickup.pickedUpAt();
        startedAt = now;
        status = TripStatus.IN_TRANSIT;
        attemptNumber = 1;
    }

    public void requirePickup(UUID order, Receipt pickup) {
        if (!orderId.equals(order) || !assignmentId.equals(pickup.assignmentId())
                || !transferId.equals(pickup.transferId()) || !packageId.equals(pickup.packageId())) {
            throw conflict();
        }
    }

    public void rotateProof(byte[] digest, Instant expiry) {
        if (status != TripStatus.IN_TRANSIT || !expiry.isAfter(startedAt)) {
            throw conflict();
        }
        proofHash = digest.clone();
        proofExpiresAt = expiry;
    }

    public void complete(byte[] digest, Instant now) {
        if (status != TripStatus.IN_TRANSIT || now.isBefore(startedAt)) {
            throw conflict();
        }
        if (proofHash == null || !now.isBefore(proofExpiresAt) || !MessageDigest.isEqual(proofHash, digest)) {
            throw new TripException(HttpStatus.FORBIDDEN, TripErrorCode.TRIP_PROOF_INVALID);
        }
        deliveredAt = now;
        status = TripStatus.DELIVERED;
        clearProof();
    }

    public void fail(TripFailureReason reason) {
        if (status != TripStatus.IN_TRANSIT || reason == null) {
            throw conflict();
        }
        clearProof();
        status = attemptNumber == 2 || reason == TripFailureReason.CUSTOMER_REFUSED
                ? TripStatus.RETURN_PENDING : TripStatus.RETRY_PENDING;
    }

    public void retry() {
        if (status != TripStatus.RETRY_PENDING || attemptNumber != 1) {
            throw conflict();
        }
        attemptNumber = 2;
        status = TripStatus.IN_TRANSIT;
    }

    public void returned() {
        if (status != TripStatus.RETURN_PENDING) {
            throw conflict();
        }
        clearProof();
        status = TripStatus.RETURNED;
    }

    private void clearProof() {
        proofHash = null;
        proofExpiresAt = null;
    }

    public TripProgress progress() {
        return TripProgress.builder().orderId(orderId).pickedUpAt(pickedUpAt).startedAt(startedAt)
                .deliveredAt(deliveredAt).status(status).attemptNumber(attemptNumber)
                .build();
    }

    private TripException conflict() {
        return new TripException(HttpStatus.CONFLICT, TripErrorCode.TRIP_STATE_CONFLICT);
    }
}
