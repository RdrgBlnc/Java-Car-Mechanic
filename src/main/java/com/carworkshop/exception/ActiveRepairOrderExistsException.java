package com.carworkshop.exception;

/** A vehicle can only have one active repair order at a time. Mapped to 409. */
public class ActiveRepairOrderExistsException extends ConflictException {

    public ActiveRepairOrderExistsException(String vehicleCode, String existingOrderCode) {
        super("Vehicle " + vehicleCode + " already has an active repair order: " + existingOrderCode);
    }
}
