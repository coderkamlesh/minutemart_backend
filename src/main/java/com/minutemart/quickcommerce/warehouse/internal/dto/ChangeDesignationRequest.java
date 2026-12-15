package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.warehouse.internal.enums.StaffDesignation;
import jakarta.validation.constraints.NotNull;

public record ChangeDesignationRequest(@NotNull StaffDesignation designation) {
}
