package com.carworkshop.exception;

import java.time.LocalDateTime;

/** The mechanic already has an overlapping appointment. */
public class AppointmentConflictException extends ConflictException {

    private final String conflictingAppointmentCode;

    public AppointmentConflictException(String mechanicCode, String conflictingAppointmentCode,
                                        LocalDateTime conflictStart, LocalDateTime conflictEnd) {
        super("Mechanic " + mechanicCode + " already has appointment " + conflictingAppointmentCode
                + " from " + conflictStart + " to " + conflictEnd);
        this.conflictingAppointmentCode = conflictingAppointmentCode;
    }

    public String getConflictingAppointmentCode() {
        return conflictingAppointmentCode;
    }
}
