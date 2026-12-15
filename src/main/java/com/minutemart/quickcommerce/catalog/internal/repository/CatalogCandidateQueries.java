package com.minutemart.quickcommerce.catalog.internal.repository;

import com.minutemart.quickcommerce.catalog.api.SkuSnapshot;
import com.minutemart.quickcommerce.catalog.api.SkuStatus;
import com.minutemart.quickcommerce.catalog.api.StorageType;
import com.minutemart.quickcommerce.catalog.api.UnitOfMeasure;
import com.minutemart.quickcommerce.catalog.internal.entity.SkuImage;
import com.minutemart.quickcommerce.catalog.internal.enums.ProductStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class CatalogCandidateQueries {
    private final NamedParameterJdbcTemplate db;

    public List<SkuSnapshot> findPublishedCandidates(String pattern, SkuStatus skuStatus, ProductStatus productStatus,
            String afterName, UUID afterId, Pageable page) {
        // Read the cursor key and product details from the same snapshot.
        return db.query("""
                SELECT s.id, s.product_id, p.category_id, p.brand_id, s.sku_code, s.name, p.name product_name,
                       s.pack_quantity, s.pack_length_cm, s.pack_width_cm, s.pack_height_cm,
                       s.unit_of_measure, s.storage_type, s.is_perishable, s.status,
                       image.id image_id, image.image_url, image.media_attachment_id
                FROM catalog.product_sku s
                JOIN catalog.product p ON p.id = s.product_id
                LEFT JOIN LATERAL (
                    SELECT i.id, i.image_url, i.media_attachment_id FROM catalog.sku_image i
                    WHERE i.sku_id = s.id
                    ORDER BY i.is_primary DESC, i.display_order, i.id LIMIT 1
                ) image ON true
                WHERE s.status = :skuStatus AND p.status = :productStatus
                  AND (lower(p.name) LIKE :pattern ESCAPE '!' OR lower(s.name) LIKE :pattern ESCAPE '!'
                       OR lower(s.sku_code) LIKE :pattern ESCAPE '!')
                  AND (p.name, s.id) > (:afterName, :afterId)
                ORDER BY p.name, s.id LIMIT :limit
                """, Map.of("pattern", pattern, "skuStatus", skuStatus.name(), "productStatus", productStatus.name(),
                        "afterName", afterName, "afterId", afterId, "limit", page.getPageSize()),
                CatalogCandidateQueries::snapshot);
    }

    private static SkuSnapshot snapshot(ResultSet rs, int row) throws SQLException {
        UUID id = rs.getObject("id", UUID.class);
        String image = rs.getObject("media_attachment_id") == null ? rs.getString("image_url")
                : SkuImage.managedPath(id, rs.getObject("image_id", UUID.class));
        return SkuSnapshot.builder()
                .id(id)
                .productId(rs.getObject("product_id", UUID.class))
                .categoryId(rs.getObject("category_id", UUID.class))
                .brandId(rs.getObject("brand_id", UUID.class))
                .skuCode(rs.getString("sku_code"))
                .name(rs.getString("name"))
                .productName(rs.getString("product_name"))
                .packQuantity(rs.getBigDecimal("pack_quantity"))
                .packLengthCm(rs.getBigDecimal("pack_length_cm"))
                .packWidthCm(rs.getBigDecimal("pack_width_cm"))
                .packHeightCm(rs.getBigDecimal("pack_height_cm"))
                .unitOfMeasure(UnitOfMeasure.valueOf(rs.getString("unit_of_measure")))
                .storageType(StorageType.valueOf(rs.getString("storage_type")))
                .perishable(rs.getBoolean("is_perishable"))
                .status(SkuStatus.valueOf(rs.getString("status")))
                .primaryImageUrl(image)
                .build();
    }
}
