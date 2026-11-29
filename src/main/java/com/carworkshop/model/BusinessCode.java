package com.carworkshop.model;

import java.util.Objects;

/**
 * Human-readable IDs shown to users, built from the database ID.
 * Example: BusinessCode.CUSTOMER.format(1L) -> "CUS-0001",
 *          BusinessCode.APPOINTMENT.format(1L) -> "APT-1001".
 *
 * Usage in a service: save the entity first (so it has an ID), then
 * entity.assignCode(BusinessCode.X.format(saved.getId())).
 */
public enum BusinessCode {
    CUSTOMER("CUS-%04d", 0),
    VEHICLE("VEH-%04d", 0),
    MECHANIC("MEC-%03d", 0),
    APPOINTMENT("APT-%04d", 1000),
    REPAIR_ORDER("RO-%04d", 1000),
    SPARE_PART("PRT-%04d", 0),
    QUOTE("QUO-%04d", 0),
    INVOICE("INV-%04d", 0),
    PAYMENT("PAY-%04d", 0);

    private final String pattern;
    private final long offset;

    BusinessCode(String pattern, long offset) {
        this.pattern = pattern;
        this.offset = offset;
    }

    public String format(Long databaseId) {
        Objects.requireNonNull(databaseId, "The entity must be saved before a code can be generated");
        return String.format(pattern, databaseId + offset);
    }
}
