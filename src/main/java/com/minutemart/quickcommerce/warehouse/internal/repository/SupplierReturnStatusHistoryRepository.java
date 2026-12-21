package com.minutemart.quickcommerce.warehouse.internal.repository;

import com.minutemart.quickcommerce.warehouse.internal.entity.SupplierReturnStatusHistory;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SupplierReturnStatusHistoryRepository extends JpaRepository<SupplierReturnStatusHistory, UUID> {
    List<SupplierReturnStatusHistory> findBySupplierReturnIdOrderByReturnVersionDesc(UUID supplierReturnId);

    boolean existsBySupplierReturnItemIdAndCreditNoteReference(UUID itemId, String reference);
}
