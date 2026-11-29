package com.carworkshop.model.enums;

/**
 * Life cycle of a spare part on a repair job:
 * <pre>
 * PLANNED  --(quote approved)-->  RESERVED  --(mechanic uses it)-->  CONSUMED
 *    |                               |
 *    +-----------(removed / order cancelled / not used)----------->  RELEASED
 * </pre>
 * PLANNED parts only count in the quote; RESERVED parts are held in stock for the order;
 * CONSUMED parts have left the stock and are charged on the invoice.
 */
public enum PartUsageStatus {
    PLANNED,
    RESERVED,
    CONSUMED,
    RELEASED;

    public boolean canTransitionTo(PartUsageStatus target) {
        return switch (this) {
            case PLANNED -> target == RESERVED || target == CONSUMED || target == RELEASED;
            case RESERVED -> target == CONSUMED || target == RELEASED;
            case CONSUMED, RELEASED -> false;
        };
    }

    /** Counted in the quote (estimate). */
    public boolean isEstimate() {
        return this == PLANNED || this == RESERVED;
    }
}
