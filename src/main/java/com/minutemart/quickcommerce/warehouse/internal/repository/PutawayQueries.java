package com.minutemart.quickcommerce.warehouse.internal.repository;

import com.minutemart.quickcommerce.warehouse.events.GoodsPutAwayEvent;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class PutawayQueries {
    private final NamedParameterJdbcTemplate db;

    public long itemCount(UUID id) {
        return db.queryForObject("SELECT count(*) FROM warehouse.putaway_item WHERE putaway_id = :id",
                Map.of("id", id), Long.class);
    }

    public List<GoodsPutAwayEvent> handoverEvents(UUID id) {
        return db.query("""
                SELECT i.id putaway_item_id, p.warehouse_id, i.bin_id, b.sku_id, po.seller_id,
                       b.batch_number, b.manufactured_at manufacture_date, b.expiry_date, l.unit_cost,
                       po.currency, i.pack_volume_m3, i.quantity, p.completed_by performed_by, p.completed_at occurred_at
                FROM warehouse.putaway_item i
                JOIN warehouse.putaway p ON p.id = i.putaway_id
                JOIN warehouse.goods_receipt r ON r.id = p.goods_receipt_id AND r.warehouse_id = p.warehouse_id
                JOIN warehouse.goods_receipt_item b ON b.id = i.goods_receipt_item_id AND b.goods_receipt_id = r.id
                JOIN warehouse.purchase_order po ON po.id = r.purchase_order_id AND po.warehouse_id = p.warehouse_id
                JOIN warehouse.purchase_order_item l ON l.id = b.purchase_order_item_id
                    AND l.purchase_order_id = po.id AND l.sku_id = b.sku_id
                WHERE i.putaway_id = :id ORDER BY i.line_number
                """, Map.of("id", id), new DataClassRowMapper<>(GoodsPutAwayEvent.class));
    }
}
