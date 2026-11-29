package com.carworkshop.exception;

/** Not enough units of a spare part in stock (step C1). */
public class InsufficientStockException extends BusinessRuleException {

    private final String partCode;
    private final int requested;
    private final int available;

    public InsufficientStockException(String partCode, int requested, int available) {
        super("Not enough stock for part " + partCode + ": requested " + requested
                + ", available " + available);
        this.partCode = partCode;
        this.requested = requested;
        this.available = available;
    }

    public String getPartCode() {
        return partCode;
    }

    public int getRequested() {
        return requested;
    }

    public int getAvailable() {
        return available;
    }
}
