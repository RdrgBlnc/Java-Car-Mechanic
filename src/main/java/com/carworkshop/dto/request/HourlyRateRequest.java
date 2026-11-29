package com.carworkshop.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record HourlyRateRequest(
        @NotNull(message = "Hourly rate is required")
        @DecimalMin(value = "0.01", message = "Hourly rate must be greater than zero")
        @Digits(integer = 6, fraction = 2, message = "Hourly rate can have at most 2 decimals")
        BigDecimal hourlyRate
) {
}
