package com.minutemart.quickcommerce.store.internal.repository;

import com.minutemart.quickcommerce.store.internal.entity.StoreStaff;
import com.minutemart.quickcommerce.store.internal.enums.StaffDesignation;
import com.minutemart.quickcommerce.store.internal.enums.StaffStatus;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StoreStaffRepository extends JpaRepository<StoreStaff, UUID> {
    Optional<StoreStaff> findByIdAndStoreId(UUID id, UUID storeId);

    Optional<StoreStaff> findByStoreIdAndAccountId(UUID storeId, UUID accountId);

    @Query("""
            select s.designation from StoreStaff s
            where s.accountId = :account and s.status = :status
            """)
    List<StaffDesignation> designations(@Param("account") UUID accountId, @Param("status") StaffStatus status);

    @Query("""
            select s from StoreStaff s
            where s.storeId = :store and (:status is null or s.status = :status)
            and (:designation is null or s.designation = :designation)
            order by s.createdAt desc, s.id
            """)
    Page<StoreStaff> list(@Param("store") UUID storeId, @Param("status") StaffStatus status,
            @Param("designation") StaffDesignation designation, Pageable pageable);
}
