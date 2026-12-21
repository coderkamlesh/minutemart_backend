package com.minutemart.quickcommerce.delivery.internal.repository;

import com.minutemart.quickcommerce.delivery.internal.entity.DeliveryTrip;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeliveryTripRepository extends JpaRepository<DeliveryTrip, UUID> {}
