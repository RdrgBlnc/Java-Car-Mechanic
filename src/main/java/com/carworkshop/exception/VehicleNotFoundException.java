package com.carworkshop.exception;

public class VehicleNotFoundException extends ResourceNotFoundException {

    /** @param identifier the vehicle code (VEH-0001) or licence plate */
    public VehicleNotFoundException(String identifier) {
        super("Vehicle", identifier);
    }
}
