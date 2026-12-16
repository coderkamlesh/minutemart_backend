package com.minutemart.quickcommerce.delivery.internal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record PickupRequest(@NotNull UUID transferId, @NotNull UUID assignmentId,
        @NotBlank @Size(max = 100) String proof, @NotBlank @Size(max = 100) String packageCode) {
    @Override
    public String toString() {
        return "PickupRequest[transferId=" + transferId + ", assignmentId=" + assignmentId + "]";
    }
}
