package com.carworkshop.dto.request;

import com.carworkshop.model.enums.Specialty;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record MechanicRequest(
        @NotBlank(message = "First name is required")
        @Size(max = 60, message = "First name can have at most 60 characters")
        String firstName,

        @NotBlank(message = "Last name is required")
        @Size(max = 60, message = "Last name can have at most 60 characters")
        String lastName,

        @NotNull(message = "Specialty is required (ENGINE, BODYWORK or ELECTRICAL)")
        Specialty specialty,

        @NotNull(message = "Hourly rate is required")
        @DecimalMin(value = "0.01", message = "Hourly rate must be greater than zero")
        @Digits(integer = 6, fraction = 2, message = "Hourly rate can have at most 2 decimals")
        BigDecimal hourlyRate
) {
}
