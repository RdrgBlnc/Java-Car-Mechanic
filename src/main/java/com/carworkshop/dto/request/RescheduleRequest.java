package com.carworkshop.dto.request;

import com.carworkshop.model.Appointment;
import jakarta.validation.constraints.Future;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record RescheduleRequest(
        @NotNull(message = "Start time is required")
        @Future(message = "Start time must be in the future")
        LocalDateTime startTime,

        @NotNull(message = "Duration is required")
        @Min(value = Appointment.MIN_DURATION_MINUTES, message = "Duration must be at least 15 minutes")
        @Max(value = Appointment.MAX_DURATION_MINUTES, message = "Duration can be at most 480 minutes")
        Integer durationMinutes
) {
}
