package com.minutemart.quickcommerce.catalog.internal.repository;

import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.catalog.internal.enums.MediaAttachmentState;
import com.minutemart.quickcommerce.catalog.internal.enums.MediaOwnerType;
import com.minutemart.quickcommerce.catalog.internal.enums.ProductStatus;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.support.DataAccessUtils;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class SkuMediaQueries {
    private final NamedParameterJdbcTemplate db;

    public Optional<UUID> findVisibleSkuObject(UUID ownerId, UUID imageId, MediaOwnerType type,
            MediaAttachmentState state, SkuStatus skuStatus, ProductStatus productStatus) {
        return DataAccessUtils.optionalResult(db.queryForList("""
                SELECT a.storage_object_id FROM catalog.media_attachment a
                JOIN catalog.sku_image i ON i.media_attachment_id = a.id
                JOIN catalog.product_sku s ON s.id = i.sku_id AND s.id = a.owner_id
                JOIN catalog.product p ON p.id = s.product_id
                WHERE s.id = :ownerId AND i.id = :imageId AND a.owner_type = :type
                  AND a.state = :state AND s.status = :skuStatus AND p.status = :productStatus
                """, Map.of("ownerId", ownerId, "imageId", imageId, "type", type.name(),
                        "state", state.name(), "skuStatus", skuStatus.name(), "productStatus", productStatus.name()),
                UUID.class));
    }
}
