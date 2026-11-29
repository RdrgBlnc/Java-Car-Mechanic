package com.carworkshop.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** Registers a new vehicle for a customer. */
public record VehicleRequest(
        @NotBlank(message = "Licence plate is required")
        @Size(max = 15, message = "Licence plate can have at most 15 characters")
        String licensePlate,

        @NotBlank(message = "Brand is required")
        @Size(max = 40, message = "Brand can have at most 40 characters")
        String brand,

        @NotBlank(message = "Model is required")
        @Size(max = 40, message = "Model can have at most 40 characters")
        String model,

        @NotNull(message = "Manufacture year is required")
        @Min(value = 1900, message = "Manufacture year must be 1900 or later")
        @Max(value = 2100, message = "Manufacture year must be 2100 or earlier")
        Integer manufactureYear,

        @NotNull(message = "Mileage is required")
        @PositiveOrZero(message = "Mileage cannot be negative")
        Integer mileageKm,

        @Size(min = 17, max = 17, message = "VIN must have exactly 17 characters")
        String vin
) {
}
