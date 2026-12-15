package com.minutemart.quickcommerce.warehouse.internal.repository;

import com.minutemart.quickcommerce.warehouse.internal.entity.SupplierReturnReplacement;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SupplierReturnReplacementRepository extends JpaRepository<SupplierReturnReplacement, UUID> {
    boolean existsBySupplierReturnItemIdAndReplacementReceiptItemId(UUID itemId, UUID batchId);

    @Query("""
            select r from SupplierReturnReplacement r where r.supplierReturnItemId in
                (select i.id from SupplierReturnItem i where i.supplierReturnId = :returnId)
            order by r.linkedAt, r.id
            """)
    List<SupplierReturnReplacement> links(@Param("returnId") UUID returnId);
}
