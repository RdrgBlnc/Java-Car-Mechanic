package com.carworkshop.exception;

public class AppointmentNotFoundException extends ResourceNotFoundException {

    public AppointmentNotFoundException(String appointmentCode) {
        super("Appointment", appointmentCode);
    }
}
