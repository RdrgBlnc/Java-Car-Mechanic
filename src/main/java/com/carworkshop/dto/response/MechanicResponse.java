package com.carworkshop.dto.response;

import com.carworkshop.model.Mechanic;
import com.carworkshop.model.enums.Specialty;

import java.math.BigDecimal;

public record MechanicResponse(
        String code,
        String fullName,
        Specialty specialty,
        BigDecimal hourlyRate,
        boolean active
) {

    public static MechanicResponse from(Mechanic mechanic) {
        return new MechanicResponse(
                mechanic.getCode(),
                mechanic.getFullName(),
                mechanic.getSpecialty(),
                mechanic.getHourlyRate(),
                mechanic.isActive());
    }
}
