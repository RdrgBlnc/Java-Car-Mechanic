package com.carworkshop.model.enums;

/**
 * PENDING -> CONFIRMED -> COMPLETED.
 * PENDING or CONFIRMED can also become CANCELLED or MISSED.
 */
public enum AppointmentStatus {
    PENDING,
    CONFIRMED,
    COMPLETED,
    CANCELLED,
    MISSED;

    /** Only pending and confirmed appointments occupy the mechanic's time. */
    public boolean blocksTimeSlot() {
        return this == PENDING || this == CONFIRMED;
    }

    public boolean canTransitionTo(AppointmentStatus target) {
        return switch (this) {
            case PENDING -> target == CONFIRMED || target == CANCELLED || target == MISSED;
            case CONFIRMED -> target == COMPLETED || target == CANCELLED || target == MISSED;
            case COMPLETED, CANCELLED, MISSED -> false;
        };
    }
}
