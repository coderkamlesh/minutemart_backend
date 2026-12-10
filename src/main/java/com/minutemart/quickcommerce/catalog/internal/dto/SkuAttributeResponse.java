package com.minutemart.quickcommerce.catalog.internal.dto;

import com.minutemart.quickcommerce.catalog.internal.entity.AttributeDefinition;
import com.minutemart.quickcommerce.catalog.internal.entity.SkuAttribute;
import com.minutemart.quickcommerce.catalog.internal.enums.AttributeDataType;
import java.util.UUID;
import lombok.Builder;

@Builder
public record SkuAttributeResponse(
        UUID attributeId,
        String name,
        AttributeDataType dataType,
        String unit,
        String value) {

    public static SkuAttributeResponse from(SkuAttribute skuAttribute, AttributeDefinition definition) {
        return SkuAttributeResponse.builder()
                .attributeId(skuAttribute.getAttributeId())
                .name(definition.getName())
                .dataType(definition.getDataType())
                .unit(definition.getUnit())
                .value(skuAttribute.getAttributeValue())
                .build();
    }
}
