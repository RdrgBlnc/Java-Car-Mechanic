package com.carworkshop.model;

import com.carworkshop.model.enums.Specialty;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

import java.math.BigDecimal;
import java.util.Locale;

/** Electrical and electronics: battery, alternator, lights, sensors, diagnostics... */
@Entity
@DiscriminatorValue("ELECTRICAL")
public class ElectricalJob extends RepairJob {

    /** Optional: the system affected, e.g. "Starter circuit". */
    @Column(length = 100)
    private String electricalSystem;

    /** Optional: diagnostic trouble code read from the car, e.g. "P0562". */
    @Column(length = 10)
    private String faultCode;

    /** Required by JPA only. */
    protected ElectricalJob() {
    }

    public ElectricalJob(String description, BigDecimal estimatedHours, String electricalSystem, String faultCode) {
        super(description, estimatedHours);
        this.electricalSystem = cleanOptional(electricalSystem);
        String code = cleanOptional(faultCode);
        this.faultCode = code == null ? null : code.toUpperCase(Locale.ROOT);
    }

    @Override
    public Specialty getRequiredSpecialty() {
        return Specialty.ELECTRICAL;
    }

    public String getElectricalSystem() {
        return electricalSystem;
    }

    public String getFaultCode() {
        return faultCode;
    }
}
