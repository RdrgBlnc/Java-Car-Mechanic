package com.carworkshop.dto.request;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Hours worked by the current mechanic. No work date = today. */
public record WorkLogRequest(
        @NotNull(message = "Hours are required")
        @DecimalMin(value = "0.01", message = "Hours must be greater than zero")
        @DecimalMax(value = "12.00", message = "One entry can be at most 12 hours")
        BigDecimal hours,

        @PastOrPresent(message = "Work date cannot be in the future")
        LocalDate workDate,

        @Size(max = 300, message = "Notes can have at most 300 characters")
        String notes
) {
}
