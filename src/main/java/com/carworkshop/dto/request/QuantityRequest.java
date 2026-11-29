package com.carworkshop.dto.request;

import com.carworkshop.model.SparePart;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** A number of units, e.g. stock received from a supplier. */
public record QuantityRequest(
        @NotNull(message = "Quantity is required")
        @Positive(message = "Quantity must be at least 1")
        @Max(value = SparePart.MAX_QUANTITY, message = "Quantity is too large")
        Integer quantity
) {
}
