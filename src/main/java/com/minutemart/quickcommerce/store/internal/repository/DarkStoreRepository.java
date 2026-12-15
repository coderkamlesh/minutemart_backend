package com.minutemart.quickcommerce.store.internal.repository;

import com.minutemart.quickcommerce.store.internal.entity.DarkStore;
import com.minutemart.quickcommerce.store.internal.enums.DarkStoreStatus;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DarkStoreRepository extends JpaRepository<DarkStore, UUID> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select w from DarkStore w where w.id = :id")
    Optional<DarkStore> findByIdForUpdate(@Param("id") UUID id);

    @Query("select w from DarkStore w where (:status is null or w.status = :status) order by w.code")
    Page<DarkStore> list(@Param("status") DarkStoreStatus status, Pageable pageable);
}
