package com.minutemart.quickcommerce.warehouse.internal.dto;

import com.minutemart.quickcommerce.warehouse.internal.enums.StaffDesignation;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record AssignStaffRequest(@NotNull UUID accountId, @NotNull StaffDesignation designation) {
}
