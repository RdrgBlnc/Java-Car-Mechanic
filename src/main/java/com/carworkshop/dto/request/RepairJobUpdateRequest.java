package com.carworkshop.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Changes a job's description and estimate. The job type cannot change. */
public record RepairJobUpdateRequest(
        @NotBlank(message = "Job description is required")
        @Size(max = 300, message = "Job description can have at most 300 characters")
        String description,

        @NotNull(message = "Estimated hours are required")
        @DecimalMin(value = "0.01", message = "Estimated hours must be greater than zero")
        @DecimalMax(value = "200.00", message = "Estimated hours can be at most 200")
        BigDecimal estimatedHours
) {
}
