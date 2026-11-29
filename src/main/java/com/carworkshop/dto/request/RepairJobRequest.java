package com.carworkshop.dto.request;

import com.carworkshop.model.enums.Specialty;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Adds a job to a repair order. "type" picks the job class:
 * ENGINE -> EngineJob, BODYWORK -> BodyworkJob, ELECTRICAL -> ElectricalJob.
 * The optional detail fields are only used by the matching type and ignored otherwise.
 */
public record RepairJobRequest(
        @NotNull(message = "Job type is required (ENGINE, BODYWORK or ELECTRICAL)")
        Specialty type,

        @NotBlank(message = "Job description is required")
        @Size(max = 300, message = "Job description can have at most 300 characters")
        String description,

        @NotNull(message = "Estimated hours are required")
        @DecimalMin(value = "0.01", message = "Estimated hours must be greater than zero")
        @DecimalMax(value = "200.00", message = "Estimated hours can be at most 200")
        BigDecimal estimatedHours,

        /* ENGINE */
        @Size(max = 100) String component,

        /* BODYWORK */
        @Size(max = 100) String bodyArea,
        Boolean paintRequired,

        /* ELECTRICAL */
        @Size(max = 100) String electricalSystem,
        @Size(max = 10) String faultCode
) {
}
