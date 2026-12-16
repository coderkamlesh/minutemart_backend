package com.minutemart.quickcommerce.delivery.internal.service;

import com.minutemart.quickcommerce.delivery.internal.entity.DeliveryTrip;
import com.minutemart.quickcommerce.delivery.internal.enums.PartnerStatus;
import com.minutemart.quickcommerce.delivery.internal.enums.TripErrorCode;
import com.minutemart.quickcommerce.delivery.internal.enums.TripStatus;
import com.minutemart.quickcommerce.delivery.internal.dto.TripProgress;
import com.minutemart.quickcommerce.delivery.internal.exception.TripException;
import com.minutemart.quickcommerce.delivery.internal.repository.DeliveryPartnerRepository;
import com.minutemart.quickcommerce.delivery.internal.repository.DeliveryTripRepository;
import com.minutemart.quickcommerce.delivery.internal.repository.TripRouteQuery;
import com.minutemart.quickcommerce.delivery.internal.repository.TripRouteQuery.Route;
import com.minutemart.quickcommerce.fulfillment.api.PackagePickupApi;
import com.minutemart.quickcommerce.fulfillment.api.PackagePickupApi.Receipt;
import com.minutemart.quickcommerce.identity.api.DeliveryPartnerAccountApi;
import com.minutemart.quickcommerce.order.api.OrderDeliveryApi;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class TripAccess {
    private final TripRouteQuery routes;
    private final DeliveryPartnerAccountApi accounts;
    private final DeliveryPartnerRepository partners;
    private final PackagePickupApi pickups;
    private final OrderDeliveryApi orders;
    private final DeliveryTripRepository trips;

    record Context(Route route, Receipt pickup, Optional<DeliveryTrip> trip) {
        TripProgress progress() {
            return trip.map(DeliveryTrip::progress).orElseGet(() -> TripProgress.builder()
                    .orderId(route.orderId()).status(TripStatus.PICKED_UP).pickedUpAt(pickup.pickedUpAt()).build());
        }

        DeliveryTrip started() {
            return trip.orElseThrow(() ->
                    new TripException(HttpStatus.CONFLICT, TripErrorCode.TRIP_STATE_CONFLICT));
        }
    }

    Context partner(UUID account, Set<String> roles, UUID assignment) {
        if (!roles.contains("DELIVERY_PARTNER")) {
            throw denied();
        }
        var route = routes.lockForPartner(account, assignment).orElseThrow(this::missing);
        if (!accounts.lockAndCheckActive(account)
                || !partners.existsByIdAndStatus(route.partnerId(), PartnerStatus.ACTIVE)) {
            throw denied();
        }
        return load(route);
    }

    Context customer(UUID account, Set<String> roles, UUID order) {
        if (!roles.contains("CUSTOMER")) {
            throw denied();
        }
        if (!orders.owns(account, order)) {
            throw missing();
        }
        return load(routes.lockForOrder(order).orElseThrow(this::missing));
    }

    private Context load(Route route) {
        var pickup = pickups.completed(route.storeId(), route.packageId())
                .filter(row -> row.packageId().equals(route.packageId())
                        && row.assignmentId().equals(route.assignmentId()) && row.partnerId().equals(route.partnerId()))
                .orElseThrow(this::missing);
        var trip = trips.findById(route.packageId());
        trip.ifPresent(row -> row.requirePickup(route.orderId(), pickup));
        return new Context(route, pickup, trip);
    }

    private TripException missing() {
        return new TripException(HttpStatus.NOT_FOUND, TripErrorCode.TRIP_NOT_FOUND);
    }

    private TripException denied() {
        return new TripException(HttpStatus.FORBIDDEN, TripErrorCode.TRIP_DENIED);
    }
}
