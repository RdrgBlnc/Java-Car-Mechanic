package com.carworkshop.model.enums;

/**
 * Life cycle of a repair order:
 * OPEN -> QUOTED -> APPROVED -> IN_PROGRESS -> COMPLETED -> INVOICED -> CLOSED.
 * An order can be CANCELLED before work starts.
 */
public enum RepairOrderStatus {
    OPEN,
    QUOTED,
    APPROVED,
    IN_PROGRESS,
    COMPLETED,
    INVOICED,
    CLOSED,
    CANCELLED;

    public boolean canTransitionTo(RepairOrderStatus target) {
        return switch (this) {
            case OPEN -> target == QUOTED || target == CANCELLED;
            case QUOTED -> target == APPROVED || target == OPEN || target == CANCELLED;
            case APPROVED -> target == IN_PROGRESS || target == CANCELLED;
            case IN_PROGRESS -> target == COMPLETED;
            case COMPLETED -> target == INVOICED;
            case INVOICED -> target == CLOSED;
            case CLOSED, CANCELLED -> false;
        };
    }

    /** Work (hours, parts) can only be logged while the order is in progress. */
    public boolean acceptsWork() {
        return this == IN_PROGRESS;
    }
}
