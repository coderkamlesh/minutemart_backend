package com.minutemart.quickcommerce.delivery.internal.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class TripRouteQuery {
    @Builder
    public record Route(UUID packageId, UUID orderId, UUID storeId, UUID assignmentId,
            UUID partnerId, UUID accountId) {}

    private static final String ROUTE = """
            SELECT i.package_id, i.order_id, i.store_id, a.assignment_id, p.id AS partner_id, p.account_id
            FROM delivery.package_intake i
            JOIN delivery.assignment a ON a.package_id = i.package_id
            JOIN delivery.partner p ON p.id = a.partner_id AND p.store_id = i.store_id
            """;

    private final NamedParameterJdbcTemplate db;

    public Optional<Route> lockForPartner(UUID accountId, UUID assignmentId) {
        return db.query(ROUTE + """
                WHERE a.assignment_id = :assignment AND p.account_id = :account
                FOR UPDATE OF i
                """, Map.of("assignment", assignmentId, "account", accountId), this::route).stream().findFirst();
    }

    public Optional<Route> lockForOrder(UUID orderId) {
        return db.query(ROUTE + " WHERE i.order_id = :orderId FOR UPDATE OF i",
                Map.of("orderId", orderId), this::route).stream().findFirst();
    }

    private Route route(ResultSet rs, int row) throws SQLException {
        return Route.builder().packageId(rs.getObject("package_id", UUID.class))
                .orderId(rs.getObject("order_id", UUID.class)).storeId(rs.getObject("store_id", UUID.class))
                .assignmentId(rs.getObject("assignment_id", UUID.class))
                .partnerId(rs.getObject("partner_id", UUID.class)).accountId(rs.getObject("account_id", UUID.class))
                .build();
    }
}
