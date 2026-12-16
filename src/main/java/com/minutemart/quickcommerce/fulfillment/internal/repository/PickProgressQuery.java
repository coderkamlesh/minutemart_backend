package com.minutemart.quickcommerce.fulfillment.internal.repository;

import com.minutemart.quickcommerce.fulfillment.internal.dto.PackageLine;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class PickProgressQuery {
    private final NamedParameterJdbcTemplate db;

    private record Count(UUID allocationId, long packs) {}

    public List<PackageLine> packageLines(UUID taskId) {
        return db.query("""
                SELECT allocation_id, sku_id, batch_id, bin_id, sum(quantity) AS quantity
                FROM fulfillment.pick_scan
                WHERE task_id = :task AND reason IS NULL
                GROUP BY allocation_id, sku_id, batch_id, bin_id
                ORDER BY allocation_id
                """, Map.of("task", taskId), new DataClassRowMapper<>(PackageLine.class));
    }

    public long completedPacks(UUID taskId) {
        return db.queryForObject("""
                SELECT CASE WHEN count(*) = 1 THEN max(scanned_packs) ELSE 0 END
                FROM fulfillment.pick_scan
                WHERE task_id = :task AND outcome = 'SCANNED' AND remaining_packs = 0
                """, Map.of("task", taskId), Long.class);
    }

    public Map<UUID, Long> counts(UUID taskId) {
        return db.query("""
                SELECT allocation_id, sum(quantity) AS packs
                FROM fulfillment.pick_scan
                WHERE task_id = :task AND reason IS NULL
                GROUP BY allocation_id
                """, Map.of("task", taskId), new DataClassRowMapper<>(Count.class))
                .stream().collect(Collectors.toMap(Count::allocationId, Count::packs));
    }
}
