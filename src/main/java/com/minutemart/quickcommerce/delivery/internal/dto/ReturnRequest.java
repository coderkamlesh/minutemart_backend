package com.minutemart.quickcommerce.delivery.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record ReturnRequest(@NotNull UUID operationId, @NotNull UUID assignmentId,
        @NotBlank @Size(max = 100) String proof) {
    @Override
    public String toString() {
        return "ReturnRequest[operationId=" + operationId + ", assignmentId=" + assignmentId + "]";
    }
}
