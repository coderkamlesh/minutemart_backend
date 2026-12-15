package com.minutemart.quickcommerce.inventory.internal.repository;

import com.minutemart.quickcommerce.inventory.internal.enums.AllocationStatus;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class TransferExpiryQueries {
    private final NamedParameterJdbcTemplate db;

    public List<UUID> expiredReservations(AllocationStatus reserved, LocalDate today, Pageable page) {
        return db.queryForList("""
                SELECT DISTINCT i.transfer_id
                FROM inventory.stock_transfer_allocation a
                JOIN inventory.stock_transfer_item i ON i.id = a.transfer_item_id
                JOIN inventory.stock s ON s.id = a.stock_id
                JOIN inventory.inventory_batch b ON b.id = s.batch_id
                WHERE a.status = :reserved AND b.expiry_date < :today
                ORDER BY i.transfer_id LIMIT :limit OFFSET :offset
                """, Map.of("reserved", reserved.name(), "today", today,
                        "limit", page.getPageSize(), "offset", page.getOffset()), UUID.class);
    }
}
