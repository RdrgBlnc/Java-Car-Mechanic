package com.carworkshop.model;

import com.carworkshop.model.enums.Specialty;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

import java.math.BigDecimal;

/** Engine and mechanical work: oil change, timing belt, brakes, gearbox... */
@Entity
@DiscriminatorValue("ENGINE")
public class EngineJob extends RepairJob {

    /** Optional: the part of the engine/drivetrain, e.g. "Timing belt". */
    @Column(length = 100)
    private String component;

    /** Required by JPA only. */
    protected EngineJob() {
    }

    public EngineJob(String description, BigDecimal estimatedHours, String component) {
        super(description, estimatedHours);
        this.component = cleanOptional(component);
    }

    @Override
    public Specialty getRequiredSpecialty() {
        return Specialty.ENGINE;
    }

    public String getComponent() {
        return component;
    }
}
