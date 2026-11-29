package com.carworkshop.model.enums;

/**
 * DRAFT -> SENT -> APPROVED or REJECTED (by the customer).
 * A DRAFT can still be recalculated; a DRAFT or SENT quote is REJECTED automatically
 * when a newer quote replaces it.
 */
public enum QuoteStatus {
    DRAFT,
    SENT,
    APPROVED,
    REJECTED;

    public boolean canTransitionTo(QuoteStatus target) {
        return switch (this) {
            case DRAFT -> target == SENT || target == REJECTED;
            case SENT -> target == APPROVED || target == REJECTED;
            case APPROVED, REJECTED -> false;
        };
    }

    /** Still waiting for a decision: a newer quote replaces it. */
    public boolean isPending() {
        return this == DRAFT || this == SENT;
    }
}
