package com.carworkshop.dto.request;

import com.carworkshop.model.Appointment;
import com.carworkshop.model.enums.AppointmentType;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/** Books an appointment. Codes are the business IDs: CUS-0001, VEH-0001, MEC-001. */
public record AppointmentRequest(
        @NotBlank(message = "Customer code is required")
        String customerCode,

        @NotBlank(message = "Vehicle code is required")
        String vehicleCode,

        @NotBlank(message = "Mechanic code is required")
        String mechanicCode,

        @NotNull(message = "Start time is required")
        @Future(message = "Start time must be in the future")
        LocalDateTime startTime,

        @NotNull(message = "Duration is required")
        @Min(value = Appointment.MIN_DURATION_MINUTES, message = "Duration must be at least 15 minutes")
        @Max(value = Appointment.MAX_DURATION_MINUTES, message = "Duration can be at most 480 minutes")
        Integer durationMinutes,

        @NotNull(message = "Appointment type is required")
        AppointmentType type,

        @Size(max = 500, message = "Notes can have at most 500 characters")
        String notes
) {
}
