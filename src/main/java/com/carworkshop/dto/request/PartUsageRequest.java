package com.carworkshop.dto.request;

import com.carworkshop.model.SparePart;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Puts a spare part on a repair job: {"partCode": "PRT-0001", "quantity": 2}. */
public record PartUsageRequest(
        @NotBlank(message = "Part code is required")
        String partCode,

        @NotNull(message = "Quantity is required")
        @Positive(message = "Quantity must be at least 1")
        @Max(value = SparePart.MAX_QUANTITY, message = "Quantity is too large")
        Integer quantity
) {
}
