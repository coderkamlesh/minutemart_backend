package com.minutemart.quickcommerce.warehouse.internal.repository;

import com.minutemart.quickcommerce.warehouse.internal.entity.WarehouseStaff;
import com.minutemart.quickcommerce.warehouse.internal.enums.StaffDesignation;
import com.minutemart.quickcommerce.warehouse.internal.enums.StaffStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface WarehouseStaffRepository extends JpaRepository<WarehouseStaff, UUID> {
    Optional<WarehouseStaff> findByIdAndWarehouseId(UUID id, UUID warehouseId);

    Optional<WarehouseStaff> findByWarehouseIdAndAccountId(UUID warehouseId, UUID accountId);

    @Query("""
            select s.designation from WarehouseStaff s
            where s.accountId = :account and s.status = :status
            """)
    List<StaffDesignation> designations(@Param("account") UUID accountId, @Param("status") StaffStatus status);

    @Query("""
            select s from WarehouseStaff s
            where s.warehouseId = :warehouse and (:status is null or s.status = :status)
            and (:designation is null or s.designation = :designation)
            order by s.createdAt desc, s.id
            """)
    Page<WarehouseStaff> list(@Param("warehouse") UUID warehouseId, @Param("status") StaffStatus status,
            @Param("designation") StaffDesignation designation, Pageable pageable);
}
