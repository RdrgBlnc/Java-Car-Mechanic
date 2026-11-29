package com.carworkshop.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Opens a repair order for a vehicle. The appointment code is optional (walk-in customers). */
public record RepairOrderRequest(
        @NotBlank(message = "Vehicle code is required")
        String vehicleCode,

        @NotBlank(message = "Problem description is required")
        @Size(max = 500, message = "Problem description can have at most 500 characters")
        String problemDescription,

        String appointmentCode
) {
}
