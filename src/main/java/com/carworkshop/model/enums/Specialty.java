package com.carworkshop.model.enums;

/** Mechanic specialties. Each RepairJob subclass belongs to one specialty. */
public enum Specialty {
    ENGINE("Engine and mechanics"),
    BODYWORK("Bodywork and paint"),
    ELECTRICAL("Electrical and electronics");

    private final String label;

    Specialty(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
