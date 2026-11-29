package com.carworkshop.dto.response;

import com.carworkshop.model.Appointment;
import com.carworkshop.model.enums.AppointmentStatus;
import com.carworkshop.model.enums.AppointmentType;

import java.time.LocalDateTime;

public record AppointmentResponse(
        String code,
        String customerCode,
        String customerName,
        String vehicleCode,
        String licensePlate,
        String mechanicCode,
        String mechanicName,
        LocalDateTime startTime,
        LocalDateTime endTime,
        int durationMinutes,
        AppointmentType type,
        AppointmentStatus status,
        String notes
) {

    public static AppointmentResponse from(Appointment appointment) {
        return new AppointmentResponse(
                appointment.getCode(),
                appointment.getCustomer().getCode(),
                appointment.getCustomer().getFullName(),
                appointment.getVehicle().getCode(),
                appointment.getVehicle().getLicensePlate(),
                appointment.getMechanic().getCode(),
                appointment.getMechanic().getFullName(),
                appointment.getStartTime(),
                appointment.getEndTime(),
                appointment.getDurationMinutes(),
                appointment.getType(),
                appointment.getStatus(),
                appointment.getNotes());
    }
}
