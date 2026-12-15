package com.minutemart.quickcommerce.store.internal.repository;

import com.minutemart.quickcommerce.store.internal.entity.StoreScheduleException;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StoreScheduleExceptionRepository extends JpaRepository<StoreScheduleException, UUID> {
    List<StoreScheduleException> findAllByStoreIdInAndExceptionDateBetween(
            Set<UUID> storeIds, LocalDate start, LocalDate end);

    @Query("""
            select e from StoreScheduleException e
            where e.storeId = :store and e.exceptionDate >= :startDate
                and e.exceptionDate <= :endDate
            order by e.exceptionDate
            """)
    List<StoreScheduleException> range(@Param("store") UUID storeId, @Param("startDate") LocalDate start,
            @Param("endDate") LocalDate end);
}
