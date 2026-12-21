package com.minutemart.quickcommerce.seller.internal.repository;

import com.minutemart.quickcommerce.seller.internal.enums.AgreementStatus;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AgreementQueries {
    private final NamedParameterJdbcTemplate db;

    public Set<UUID> withCurrentAgreement(Set<UUID> ids, AgreementStatus status, LocalDate today) {
        if (ids.isEmpty()) {
            return Set.of();
        }
        return Set.copyOf(db.queryForList("""
                SELECT seller_id FROM seller.seller_agreement
                WHERE seller_id IN (:ids) AND status = :status
                  AND effective_from <= :today AND effective_until >= :today
                GROUP BY seller_id HAVING count(*) = 1
                """, Map.of("ids", ids, "status", status.name(), "today", today), UUID.class));
    }
}
