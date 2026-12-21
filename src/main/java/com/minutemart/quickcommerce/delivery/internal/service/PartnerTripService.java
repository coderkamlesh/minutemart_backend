package com.minutemart.quickcommerce.delivery.internal.service;

import com.minutemart.quickcommerce.delivery.internal.dto.PartnerTrip;
import com.minutemart.quickcommerce.delivery.internal.dto.ReturnProof;
import com.minutemart.quickcommerce.delivery.internal.dto.TripCompleteRequest;
import com.minutemart.quickcommerce.delivery.internal.dto.TripFailureRequest;
import com.minutemart.quickcommerce.delivery.internal.dto.TripReceipt;
import com.minutemart.quickcommerce.delivery.internal.entity.DeliveryTrip;
import com.minutemart.quickcommerce.delivery.internal.enums.TripAction;
import com.minutemart.quickcommerce.delivery.internal.enums.TripErrorCode;
import com.minutemart.quickcommerce.delivery.internal.enums.TripStatus;
import com.minutemart.quickcommerce.delivery.internal.exception.TripException;
import com.minutemart.quickcommerce.delivery.internal.repository.DeliveryTripRepository;
import com.minutemart.quickcommerce.delivery.internal.repository.TripOperations;
import com.minutemart.quickcommerce.delivery.internal.repository.TripOperations.Request;
import com.minutemart.quickcommerce.order.api.OrderDeliveryApi;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class PartnerTripService {
    private final TripAccess access;
    private final OrderDeliveryApi orders;
    private final DeliveryTripRepository trips;
    private final TripOperations operations;
    private final ReturnProofs proofs;

    public PartnerTrip get(UUID account, Set<String> roles, UUID assignment) {
        var context = access.partner(account, roles, assignment);
        var progress = context.progress();
        var destination = progress.status() == TripStatus.IN_TRANSIT
                ? orders.destination(progress.orderId(), context.route().storeId()).orElseThrow(this::conflict)
                : null;
        UUID returnStore = progress.status() == TripStatus.RETURN_PENDING ? context.route().storeId() : null;
        return new PartnerTrip(assignment, progress, destination, returnStore);
    }

    public TripReceipt start(UUID account, Set<String> roles, UUID assignment, UUID operation) {
        return apply(access.partner(account, roles, assignment), new Request(operation, TripAction.START, null, null));
    }

    public TripReceipt fail(UUID account, Set<String> roles, UUID assignment, TripFailureRequest request) {
        return apply(access.partner(account, roles, assignment),
                new Request(request.operationId(), TripAction.FAIL, request.reason(), null));
    }

    public TripReceipt retry(UUID account, Set<String> roles, UUID assignment, UUID operation) {
        return apply(access.partner(account, roles, assignment), new Request(operation, TripAction.RETRY, null, null));
    }

    public TripReceipt complete(UUID account, Set<String> roles, UUID assignment, TripCompleteRequest request) {
        return apply(access.partner(account, roles, assignment),
                new Request(request.operationId(), TripAction.COMPLETE, null, ProofDigest.hash(request.proof())));
    }

    private TripReceipt apply(TripAccess.Context context, Request request) {
        var route = context.route();
        var saved = operations.replay(route, request);
        if (saved.isPresent()) {
            return saved.get();
        }
        var now = Instant.now().truncatedTo(ChronoUnit.MICROS);
        var progress = switch (request.action()) {
            case START -> {
                if (context.trip().isPresent()) {
                    throw conflict();
                }
                yield trips.saveAndFlush(new DeliveryTrip(route.orderId(), context.pickup(), now)).progress();
            }
            case FAIL -> {
                context.started().fail(request.reason());
                yield context.progress();
            }
            case RETRY -> {
                context.started().retry();
                yield context.progress();
            }
            case COMPLETE -> {
                context.started().complete(request.proofHash(), now);
                yield context.progress();
            }
            case RETURN -> throw conflict();
        };
        return operations.record(route, request, progress, now);
    }

    public ReturnProof returnProof(UUID account, Set<String> roles, UUID assignment) {
        var context = access.partner(account, roles, assignment);
        if (context.progress().status() != TripStatus.RETURN_PENDING) {
            throw conflict();
        }
        return proofs.issue(assignment);
    }

    private TripException conflict() {
        return new TripException(HttpStatus.CONFLICT, TripErrorCode.TRIP_STATE_CONFLICT);
    }
}
