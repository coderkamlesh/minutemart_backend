package com.minutemart.quickcommerce.inventory.internal.repository;

import com.minutemart.quickcommerce.inventory.internal.entity.StockLocation;
import com.minutemart.quickcommerce.inventory.internal.enums.StockLocationType;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StockLocationRepository extends JpaRepository<StockLocation, UUID> {
    @Modifying
    @Query(value = """
            INSERT INTO inventory.stock_location (id, location_type, reference_id, status)
            VALUES (:id, :locationType, :reference, 'ACTIVE')
            ON CONFLICT (location_type, reference_id) DO NOTHING
            """, nativeQuery = true)
    void ensureLocation(@Param("id") UUID id, @Param("locationType") String locationType,
            @Param("reference") UUID reference);

    @Query("select l.id from StockLocation l where l.locationType = :type and l.referenceId = :reference")
    UUID locationId(@Param("type") StockLocationType type, @Param("reference") UUID reference);
}
