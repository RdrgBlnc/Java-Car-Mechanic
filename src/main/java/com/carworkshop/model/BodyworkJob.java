package com.carworkshop.model;

import com.carworkshop.model.enums.Specialty;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;

import java.math.BigDecimal;

/** Bodywork and paint: dents, scratches, bumpers, panels... */
@Entity
@DiscriminatorValue("BODYWORK")
public class BodyworkJob extends RepairJob {

    /** Optional: where on the car, e.g. "Front left door". */
    @Column(length = 100)
    private String bodyArea;

    @Column
    private Boolean paintRequired;

    /** Required by JPA only. */
    protected BodyworkJob() {
    }

    public BodyworkJob(String description, BigDecimal estimatedHours, String bodyArea, boolean paintRequired) {
        super(description, estimatedHours);
        this.bodyArea = cleanOptional(bodyArea);
        this.paintRequired = paintRequired;
    }

    @Override
    public Specialty getRequiredSpecialty() {
        return Specialty.BODYWORK;
    }

    public String getBodyArea() {
        return bodyArea;
    }

    public boolean isPaintRequired() {
        return Boolean.TRUE.equals(paintRequired);
    }
}
