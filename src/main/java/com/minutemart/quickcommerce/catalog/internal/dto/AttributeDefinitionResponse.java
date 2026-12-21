package com.minutemart.quickcommerce.catalog.internal.dto;

import com.minutemart.quickcommerce.catalog.internal.entity.AttributeDefinition;
import com.minutemart.quickcommerce.catalog.internal.enums.AttributeDataType;
import java.util.UUID;
import lombok.Builder;

@Builder
public record AttributeDefinitionResponse(
        UUID id,
        UUID categoryId,
        String name,
        AttributeDataType dataType,
        String unit) {

    public static AttributeDefinitionResponse from(AttributeDefinition definition) {
        return AttributeDefinitionResponse.builder()
                .id(definition.getId())
                .categoryId(definition.getCategoryId())
                .name(definition.getName())
                .dataType(definition.getDataType())
                .unit(definition.getUnit())
                .build();
    }
}
