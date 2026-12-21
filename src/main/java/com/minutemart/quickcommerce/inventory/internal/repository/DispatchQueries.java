package com.minutemart.quickcommerce.inventory.internal.repository;

import com.minutemart.quickcommerce.inventory.internal.dto.DispatchVolume;
import com.minutemart.quickcommerce.inventory.internal.dto.TransitLine;
import com.minutemart.quickcommerce.inventory.internal.dto.TransitPage;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class DispatchQueries {
    private final NamedParameterJdbcTemplate db;

    private static final String TRANSIT = """
            FROM inventory.transfer_dispatch_item line
            JOIN inventory.transfer_dispatch d ON d.id = line.dispatch_id
            JOIN inventory.stock_transfer t ON t.id = d.transfer_id
            JOIN inventory.stock_transfer_allocation a ON a.id = line.allocation_id
            JOIN inventory.stock s ON s.id = a.stock_id
            WHERE line.received_quantity < line.quantity - line.shortage_quantity
              AND ((:source AND t.warehouse_id = :site) OR (NOT :source AND t.store_id = :site))
            """;

    public List<DispatchVolume> dispatchedVolumes(Set<UUID> binIds) {
        if (binIds.isEmpty()) {
            return List.of();
        }
        return db.query("""
                SELECT bin_id, sum(volume_m3) total FROM inventory.transfer_dispatch_item
                WHERE bin_id IN (:binIds) GROUP BY bin_id
                """, Map.of("binIds", binIds), new DataClassRowMapper<>(DispatchVolume.class));
    }

    public TransitPage transit(boolean source, UUID site, Pageable page) {
        var params = new MapSqlParameterSource("source", source).addValue("site", site)
                .addValue("limit", page.getPageSize()).addValue("offset", page.getOffset());
        var lines = db.query("""
                SELECT t.id transfer_id, d.id dispatch_id, line.id dispatch_item_id, s.sku_id, s.batch_id,
                       line.quantity dispatched_quantity, d.dispatched_at,
                       line.quantity - line.received_quantity - line.shortage_quantity outstanding_quantity
                """ + TRANSIT + " ORDER BY d.dispatched_at, line.id LIMIT :limit OFFSET :offset",
                params, new DataClassRowMapper<>(TransitLine.class));
        long total = db.queryForObject("SELECT count(*) " + TRANSIT, params, Long.class);
        return new TransitPage(List.copyOf(lines), page.getPageNumber(), page.getPageSize(), total);
    }
}
