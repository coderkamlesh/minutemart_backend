package com.minutemart.quickcommerce.delivery.internal.entity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minutemart.quickcommerce.delivery.internal.enums.TripFailureReason;
import com.minutemart.quickcommerce.delivery.internal.enums.TripStatus;
import com.minutemart.quickcommerce.delivery.internal.exception.TripException;
import com.minutemart.quickcommerce.fulfillment.api.PackagePickupApi.Receipt;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DeliveryTripTest {
    private static final Instant PICKED = Instant.parse("2026-12-16T10:00:00Z");
    private static final Instant STARTED = PICKED.plusSeconds(60);

    private DeliveryTrip trip() {
        return new DeliveryTrip(UUID.randomUUID(), Receipt.builder()
                .transferId(UUID.randomUUID()).packageId(UUID.randomUUID())
                .assignmentId(UUID.randomUUID()).partnerId(UUID.randomUUID())
                .handedOverBy(UUID.randomUUID()).pickedUpAt(PICKED).build(), STARTED);
    }

    @Test
    void returnReceiptClosesOnlyReturnPendingTrip() {
        var trip = trip();
        assertThat(trip.progress().status()).isEqualTo(TripStatus.IN_TRANSIT);

        trip.fail(TripFailureReason.CUSTOMER_REFUSED);
        assertThat(trip.progress().status()).isEqualTo(TripStatus.RETURN_PENDING);

        trip.returned();
        assertThat(trip.progress().status()).isEqualTo(TripStatus.RETURNED);
        assertThatThrownBy(trip::returned).isInstanceOf(TripException.class);
        assertThatThrownBy(trip::retry).isInstanceOf(TripException.class);
    }

    @Test
    void unavailableCustomerRetriesOnceBeforeReturning() {
        var trip = trip();
        trip.fail(TripFailureReason.CUSTOMER_UNAVAILABLE);
        assertThat(trip.progress().status()).isEqualTo(TripStatus.RETRY_PENDING);
        assertThatThrownBy(trip::returned).isInstanceOf(TripException.class);

        trip.retry();
        assertThat(trip.progress().status()).isEqualTo(TripStatus.IN_TRANSIT);
        assertThat(trip.progress().attemptNumber()).isEqualTo(2);

        trip.fail(TripFailureReason.CUSTOMER_UNAVAILABLE);
        assertThat(trip.progress().status()).isEqualTo(TripStatus.RETURN_PENDING);
        trip.returned();
        assertThat(trip.progress().status()).isEqualTo(TripStatus.RETURNED);
    }
}
