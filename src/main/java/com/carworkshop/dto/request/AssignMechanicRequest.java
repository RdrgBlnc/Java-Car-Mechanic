package com.carworkshop.dto.request;

import jakarta.validation.constraints.NotBlank;

public record AssignMechanicRequest(
        @NotBlank(message = "Mechanic code is required")
        String mechanicCode
) {
}
