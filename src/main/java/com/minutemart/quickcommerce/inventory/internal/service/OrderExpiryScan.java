package com.minutemart.quickcommerce.inventory.internal.service;

import com.minutemart.quickcommerce.inventory.api.StockReservationApi;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@Slf4j
@RequiredArgsConstructor(access = AccessLevel.PACKAGE)
class OrderExpiryScan {
    private final StockReservationApi reservations;
    private final NamedParameterJdbcTemplate db;

    @Scheduled(initialDelay = 60_000, fixedDelay = 60_000)
    public void expire() {
        var due = db.queryForList("""
                SELECT r.order_id FROM inventory.stock_reservation r WHERE r.status='ACTIVE'
                  AND (r.expires_at<=CURRENT_TIMESTAMP OR EXISTS (
                    SELECT 1 FROM inventory.stock_reservation_item i
                    JOIN inventory.stock_reservation_allocation a ON a.reservation_item_id=i.id
                    JOIN inventory.stock s ON s.id=a.stock_id JOIN inventory.inventory_batch b ON b.id=s.batch_id
                    WHERE i.reservation_id=r.id AND b.expiry_date<:today))
                ORDER BY r.expires_at,r.id LIMIT 250
                """,
                new MapSqlParameterSource("today", InventoryDates.today()), UUID.class);
        for (var order : due) {
            try {
                reservations.getByOrderId(order);
            } catch (RuntimeException ex) {
                log.error("Reservation expiry failed for order {}", order, ex);
            }
        }
    }
}
