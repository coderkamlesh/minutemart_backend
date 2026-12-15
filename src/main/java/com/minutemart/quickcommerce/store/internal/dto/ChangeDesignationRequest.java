package com.minutemart.quickcommerce.store.internal.dto;

import com.minutemart.quickcommerce.store.internal.enums.StaffDesignation;
import jakarta.validation.constraints.NotNull;

public record ChangeDesignationRequest(@NotNull StaffDesignation designation) {
}
