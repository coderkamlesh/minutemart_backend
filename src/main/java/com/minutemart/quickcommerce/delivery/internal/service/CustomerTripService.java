package com.minutemart.quickcommerce.delivery.internal.service;

import com.minutemart.quickcommerce.delivery.internal.dto.DeliveryProof;
import com.minutemart.quickcommerce.delivery.internal.dto.TripProgress;
import com.minutemart.quickcommerce.delivery.internal.enums.TripErrorCode;
import com.minutemart.quickcommerce.delivery.internal.exception.TripException;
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
public class CustomerTripService {
    private final TripAccess access;

    public TripProgress get(UUID account, Set<String> roles, UUID order) {
        return access.customer(account, roles, order).progress();
    }

    public DeliveryProof issue(UUID account, Set<String> roles, UUID order) {
        var context = access.customer(account, roles, order);
        if (context.route().accountId().equals(account)) {
            throw new TripException(HttpStatus.FORBIDDEN, TripErrorCode.TRIP_DENIED);
        }
        String token = UUID.randomUUID().toString();
        var expiry = Instant.now().plus(5, ChronoUnit.MINUTES).truncatedTo(ChronoUnit.MICROS);
        context.started().rotateProof(ProofDigest.hash(token), expiry);
        return new DeliveryProof(order, token, expiry);
    }
}
