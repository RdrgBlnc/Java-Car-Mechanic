package com.carworkshop.dto.request;

import com.carworkshop.model.SparePart;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/** Adds a new part to the catalogue. */
public record SparePartRequest(
        @NotBlank(message = "Part number is required")
        @Size(max = 40, message = "Part number can have at most 40 characters")
        String partNumber,

        @NotBlank(message = "Name is required")
        @Size(max = 100, message = "Name can have at most 100 characters")
        String name,

        @NotNull(message = "Unit price is required")
        @DecimalMin(value = "0.01", message = "Unit price must be greater than zero")
        @Digits(integer = 8, fraction = 2, message = "Unit price can have at most 2 decimals")
        BigDecimal unitPrice,

        @NotNull(message = "Initial stock is required")
        @PositiveOrZero(message = "Initial stock cannot be negative")
        @Max(value = SparePart.MAX_QUANTITY, message = "Initial stock is too large")
        Integer initialStock,

        @NotNull(message = "Reorder level is required")
        @PositiveOrZero(message = "Reorder level cannot be negative")
        @Max(value = SparePart.MAX_QUANTITY, message = "Reorder level is too large")
        Integer reorderLevel
) {
}
