package com.carworkshop.dto.request;

import com.carworkshop.model.enums.RepairOrderStatus;
import jakarta.validation.constraints.NotNull;

public record RepairOrderStatusRequest(
        @NotNull(message = "Status is required")
        RepairOrderStatus status
) {
}
